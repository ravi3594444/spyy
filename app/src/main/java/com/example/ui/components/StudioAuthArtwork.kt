package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftNeonBlue
import com.example.ui.theme.SoftNeonBlueTint
import com.example.ui.theme.SoftNeonGreen
import com.example.ui.theme.SoftNeonGreenDeep
import com.example.ui.theme.SoftNeonGreenTint
import com.example.ui.theme.UberInk
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-screen studio architectural vector backdrop: subtle dot grid, neon radial blooms,
 * and delicate orbital hairline rings for the pure-white login screen.
 */
@Composable
fun StudioAmbientVectorBackdrop(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val slowOrbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "slowOrbit",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SoftNeonBlue.copy(alpha = 0.13f),
                    SoftNeonBlueTint.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.14f),
                radius = size.width * 0.72f,
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.88f, size.height * 0.14f),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SoftNeonGreen.copy(alpha = 0.13f),
                    SoftNeonGreenTint.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.12f, size.height * 0.42f),
                radius = size.width * 0.68f,
            ),
            radius = size.width * 0.68f,
            center = Offset(size.width * 0.12f, size.height * 0.42f),
        )

        val step = 22.dp.toPx()
        val maxY = size.height * 0.62f
        var y = step
        while (y < maxY) {
            val fadeY = (1f - (y / maxY)).coerceIn(0f, 1f)
            var x = step
            while (x < size.width) {
                drawCircle(
                    color = UberInk.copy(alpha = 0.055f * fadeY),
                    radius = 1.1.dp.toPx(),
                    center = Offset(x, y),
                )
                x += step
            }
            y += step
        }

        val heroCenter = Offset(size.width * 0.5f, size.height * 0.30f)
        rotate(degrees = slowOrbit, pivot = heroCenter) {
            drawCircle(
                color = SoftNeonBlue.copy(alpha = 0.12f),
                radius = size.width * 0.42f,
                center = heroCenter,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f)),
                ),
            )
        }
        rotate(degrees = -slowOrbit * 0.7f, pivot = heroCenter) {
            drawCircle(
                color = SoftNeonGreen.copy(alpha = 0.14f),
                radius = size.width * 0.31f,
                center = heroCenter,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f)),
                ),
            )
        }
    }
}

/**
 * Studio-grade animated SVG composition showing a 2nd/friend camera device streaming
 * live through an optical neon bridge to the primary monitor device.
 */
@Composable
fun StudioLiveLinkSvgHero(
    pendingDeepLinkCode: String?,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "heroVectorAnim")

    val floatPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "floatPhase",
    )

    val packetProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "packetProgress",
    )

    val radarPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radarPulse",
    )

    val apertureSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "apertureSpin",
    )

    val leftFloat = sin(floatPhase) * 6f
    val rightFloat = sin(floatPhase + PI.toFloat()) * 6f
    val chipFloat = sin(floatPhase + 1.2f) * 4f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(292.dp),
        shape = RoundedCornerShape(28.dp),
        color = PureWhite.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, SoftNeonBlue.copy(alpha = 0.16f)),
        shadowElevation = 2.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SoftNeonBlue.copy(alpha = 0.10f),
                            SoftNeonGreen.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.84f),
                        radius = w * 0.45f,
                    ),
                    topLeft = Offset(w * 0.1f, h * 0.68f),
                    size = Size(w * 0.8f, h * 0.3f),
                )

                val phoneW = (w * 0.28f).coerceIn(82.dp.toPx(), 112.dp.toPx())
                val phoneH = phoneW * 1.72f

                val leftOrigin = Offset(
                    x = w * 0.08f,
                    y = (h - phoneH) * 0.54f + leftFloat.dp.toPx(),
                )
                val rightOrigin = Offset(
                    x = w * 0.92f - phoneW,
                    y = (h - phoneH) * 0.46f + rightFloat.dp.toPx(),
                )

                val startPt = Offset(leftOrigin.x + phoneW * 0.94f, leftOrigin.y + phoneH * 0.34f)
                val endPt = Offset(rightOrigin.x + phoneW * 0.06f, rightOrigin.y + phoneH * 0.48f)
                val ctrl1 = Offset(w * 0.42f, h * 0.16f)
                val ctrl2 = Offset(w * 0.58f, h * 0.82f)

                val bridgePath = Path().apply {
                    moveTo(startPt.x, startPt.y)
                    cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, endPt.x, endPt.y)
                }

                drawPath(
                    path = bridgePath,
                    brush = Brush.horizontalGradient(listOf(SoftNeonGreen.copy(alpha = 0.20f), SoftNeonBlue.copy(alpha = 0.22f))),
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = bridgePath,
                    brush = Brush.horizontalGradient(listOf(SoftNeonGreen, SoftNeonBlue)),
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), phase = -packetProgress * 66f),
                    ),
                )

                listOf(0f, 0.33f, 0.66f).forEach { offset ->
                    val t = (packetProgress + offset) % 1f
                    val pt = cubicBezierPoint(startPt, ctrl1, ctrl2, endPt, t)
                    val packetColor = if (t < 0.5f) SoftNeonGreen else SoftNeonBlue
                    drawCircle(
                        color = packetColor.copy(alpha = 0.26f),
                        radius = 8.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = PureWhite,
                        radius = 3.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = packetColor,
                        radius = 2.dp.toPx(),
                        center = pt,
                    )
                }

                val bridgeMid = Offset(w * 0.5f, h * 0.5f)
                drawCircle(
                    color = SoftNeonBlue.copy(alpha = (1f - radarPulse) * 0.32f),
                    radius = 22.dp.toPx() + radarPulse * 28.dp.toPx(),
                    center = bridgeMid,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                val secondPulse = (radarPulse + 0.5f) % 1f
                drawCircle(
                    color = SoftNeonGreen.copy(alpha = (1f - secondPulse) * 0.32f),
                    radius = 22.dp.toPx() + secondPulse * 28.dp.toPx(),
                    center = bridgeMid,
                    style = Stroke(width = 1.6.dp.toPx()),
                )

                drawSenderCameraPhone(
                    origin = leftOrigin,
                    phoneSize = Size(phoneW, phoneH),
                    apertureSpin = apertureSpin,
                    pulse = radarPulse,
                )

                drawReceiverMonitorPhone(
                    origin = rightOrigin,
                    phoneSize = Size(phoneW, phoneH),
                    wavePhase = floatPhase,
                    pulse = radarPulse,
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .graphicsLayer {
                        translationY = (chipFloat * 0.6f).dp.toPx()
                    },
                shape = CircleShape,
                color = PureWhite,
                shadowElevation = 6.dp,
                border = BorderStroke(1.2.dp, SoftNeonBlue.copy(alpha = 0.35f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_lenslink_mark),
                        contentDescription = "LensLink optical hub",
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp)
                    .offset(y = (chipFloat * 0.4f).dp),
                shape = CircleShape,
                color = PureWhite.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SoftNeonGreen.copy(alpha = 0.4f)),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SoftNeonGreen)
                    )
                    Text(
                        text = "CCTV · CAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = UberInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 12.dp)
                    .offset(y = (-chipFloat * 0.4f).dp),
                shape = CircleShape,
                color = SoftNeonBlueTint.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, SoftNeonBlue.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SoftNeonBlue)
                    )
                    Text(
                        text = "LIVE LINK",
                        style = MaterialTheme.typography.labelSmall,
                        color = UberInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (!pendingDeepLinkCode.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.96f),
                    border = BorderStroke(1.2.dp, SoftNeonBlue.copy(alpha = 0.6f)),
                    shadowElevation = 3.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Invite ready",
                            tint = SoftNeonBlue,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = pendingDeepLinkCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = UberInk,
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 12.dp),
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SoftNeonGreenDeep)
                        )
                        Text(
                            text = "SCREEN · HD",
                            style = MaterialTheme.typography.labelSmall,
                            color = UberInk,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSenderCameraPhone(
    origin: Offset,
    phoneSize: Size,
    apertureSpin: Float,
    pulse: Float,
) {
    val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
    val inset = 5.dp.toPx()

    drawRoundRect(
        color = SoftNeonGreen.copy(alpha = 0.12f),
        topLeft = Offset(origin.x + 2.dp.toPx(), origin.y + 8.dp.toPx()),
        size = phoneSize,
        cornerRadius = radius,
    )

    drawRoundRect(
        color = PureWhite,
        topLeft = origin,
        size = phoneSize,
        cornerRadius = radius,
    )
    drawRoundRect(
        color = UberInk.copy(alpha = 0.85f),
        topLeft = origin,
        size = phoneSize,
        cornerRadius = radius,
        style = Stroke(width = 1.8.dp.toPx()),
    )

    val screenTop = Offset(origin.x + inset, origin.y + inset * 1.4f)
    val screenSize = Size(phoneSize.width - inset * 2, phoneSize.height - inset * 2.8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF101824), Color(0xFF172536))
        ),
        topLeft = screenTop,
        size = screenSize,
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
    )

    val lensCenter = Offset(origin.x + phoneSize.width * 0.5f, origin.y + phoneSize.height * 0.44f)
    val lensRadius = phoneSize.width * 0.26f

    rotate(degrees = apertureSpin, pivot = lensCenter) {
        drawCircle(
            color = SoftNeonGreen.copy(alpha = 0.7f),
            radius = lensRadius * 1.28f,
            center = lensCenter,
            style = Stroke(
                width = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)),
            ),
        )
    }

    drawCircle(
        color = Color(0xFF0A111A),
        radius = lensRadius,
        center = lensCenter,
    )
    drawCircle(
        color = SoftNeonBlue.copy(alpha = 0.65f),
        radius = lensRadius * 0.72f,
        center = lensCenter,
        style = Stroke(width = 2.dp.toPx()),
    )
    drawCircle(
        color = SoftNeonGreen,
        radius = lensRadius * 0.30f,
        center = lensCenter,
    )
    drawCircle(
        color = PureWhite.copy(alpha = 0.9f),
        radius = lensRadius * 0.13f,
        center = Offset(lensCenter.x + lensRadius * 0.34f, lensCenter.y - lensRadius * 0.34f),
    )

    val recCenter = Offset(screenTop.x + 11.dp.toPx(), screenTop.y + 11.dp.toPx())
    drawCircle(
        color = SoftNeonGreen.copy(alpha = (1f - pulse) * 0.55f),
        radius = 3.dp.toPx() + pulse * 5.dp.toPx(),
        center = recCenter,
    )
    drawCircle(
        color = SoftNeonGreen,
        radius = 2.8.dp.toPx(),
        center = recCenter,
    )

    drawRoundRect(
        color = PureWhite.copy(alpha = 0.22f),
        topLeft = Offset(origin.x + phoneSize.width * 0.28f, origin.y + phoneSize.height * 0.80f),
        size = Size(phoneSize.width * 0.44f, 4.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
}

private fun DrawScope.drawReceiverMonitorPhone(
    origin: Offset,
    phoneSize: Size,
    wavePhase: Float,
    pulse: Float,
) {
    val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
    val inset = 5.dp.toPx()

    drawRoundRect(
        color = SoftNeonBlue.copy(alpha = 0.14f),
        topLeft = Offset(origin.x - 2.dp.toPx(), origin.y + 8.dp.toPx()),
        size = phoneSize,
        cornerRadius = radius,
    )

    drawRoundRect(
        color = UberInk,
        topLeft = origin,
        size = phoneSize,
        cornerRadius = radius,
    )
    drawRoundRect(
        color = SoftNeonBlue.copy(alpha = 0.55f),
        topLeft = origin,
        size = phoneSize,
        cornerRadius = radius,
        style = Stroke(width = 1.5.dp.toPx()),
    )

    val screenTop = Offset(origin.x + inset, origin.y + inset * 1.4f)
    val screenSize = Size(phoneSize.width - inset * 2, phoneSize.height - inset * 2.8f)
    drawRoundRect(
        color = PureWhite,
        topLeft = screenTop,
        size = screenSize,
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
    )

    val stageTop = Offset(screenTop.x + 6.dp.toPx(), screenTop.y + 12.dp.toPx())
    val stageSize = Size(screenSize.width - 12.dp.toPx(), screenSize.height * 0.50f)
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFF0E1B2A), Color(0xFF132A42))
        ),
        topLeft = stageTop,
        size = stageSize,
        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
    )

    val waveY = stageTop.y + stageSize.height * 0.55f
    val barCount = 7
    val barSpacing = (stageSize.width - 18.dp.toPx()) / (barCount - 1)
    for (i in 0 until barCount) {
        val barX = stageTop.x + 9.dp.toPx() + i * barSpacing
        val amp = (0.35f + 0.65f * ((sin(wavePhase + i * 0.9f) + 1f) * 0.5f))
        val barH = stageSize.height * 0.34f * amp
        val barColor = if (i % 2 == 0) SoftNeonBlue else SoftNeonGreen
        drawLine(
            color = barColor,
            start = Offset(barX, waveY - barH / 2f),
            end = Offset(barX, waveY + barH / 2f),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    val liveDot = Offset(stageTop.x + 8.dp.toPx(), stageTop.y + 8.dp.toPx())
    drawCircle(
        color = SoftNeonGreen.copy(alpha = (1f - pulse) * 0.5f),
        radius = 2.5.dp.toPx() + pulse * 4.dp.toPx(),
        center = liveDot,
    )
    drawCircle(
        color = SoftNeonGreen,
        radius = 2.4.dp.toPx(),
        center = liveDot,
    )

    val controlsY = stageTop.y + stageSize.height + 16.dp.toPx()
    val cx = screenTop.x + screenSize.width * 0.5f
    val gap = screenSize.width * 0.24f
    listOf(
        Triple(cx - gap, SoftNeonBlueTint, SoftNeonBlue),
        Triple(cx, SoftNeonGreenTint, SoftNeonGreenDeep),
        Triple(cx + gap, Color(0xFFFFEBEE), Color(0xFFE53935)),
    ).forEach { (x, bg, fg) ->
        drawCircle(
            color = bg,
            radius = 7.dp.toPx(),
            center = Offset(x, controlsY),
        )
        drawCircle(
            color = fg,
            radius = 2.6.dp.toPx(),
            center = Offset(x, controlsY),
        )
    }

    drawRoundRect(
        color = Color(0xFFEBF0F6),
        topLeft = Offset(screenTop.x + 10.dp.toPx(), controlsY + 13.dp.toPx()),
        size = Size(screenSize.width - 20.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
}

private fun cubicBezierPoint(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    t: Float,
): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    val x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x
    val y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    return Offset(x, y)
}
