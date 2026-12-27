package com.uconnect.app.core.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LogoPrimaryEmerald = Color(0xFF047857)
private val LogoBrightMint = Color(0xFF34D399)
private val SplashMintBg = Color(0xFFF0FDF4)
private val SplashTitleEmerald = Color(0xFF064E3B)
private val SplashTaglineMuted = Color(0xFF3B5247)

/**
 * Logo U-Connect dengan animasi stroke-drawing mengalir ala Threads.
 * Dapat digunakan di Splash Screen maupun TopAppBar Beranda.
 */
@Composable
fun AnimatedUConnectLogo(
    modifier: Modifier = Modifier,
    durationMillis: Int = 780,
    startDelayMillis: Long = 0L,
    playAnimation: Boolean = true
) {
    val isPreview = LocalInspectionMode.current
    val initialProgress = if (isPreview || !playAnimation) 1f else 0f

    val progress1 = remember { Animatable(initialProgress) }
    val progress2 = remember { Animatable(initialProgress) }
    val scaleAnim = remember { Animatable(if (isPreview || !playAnimation) 1f else 0.90f) }

    val path1 = remember {
        PathParser().parsePathString("M91,33A40,40 0,1 0,90 91L109,71").toPath()
    }
    val path2 = remember {
        PathParser().parsePathString("M109,92A40,40 0,1 0,110 34L91,54").toPath()
    }
    val measure1 = remember(path1) { PathMeasure().apply { setPath(path1, false) } }
    val measure2 = remember(path2) { PathMeasure().apply { setPath(path2, false) } }
    val segment1 = remember { Path() }
    val segment2 = remember { Path() }

    LaunchedEffect(playAnimation, isPreview) {
        if (isPreview || !playAnimation) return@LaunchedEffect
        if (startDelayMillis > 0L) delay(startDelayMillis)

        launch {
            progress1.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(110L)
            progress2.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay((durationMillis * 0.55f).toLong())
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Canvas(
        modifier = modifier
            .aspectRatio(200f / 125f)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
    ) {
        val sx = size.width / 200f
        val sy = size.height / 125f

        withTransform({
            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
        }) {
            val p1 = progress1.value
            if (p1 > 0f) {
                segment1.reset()
                measure1.getSegment(0f, measure1.length * p1, segment1, true)
                drawPath(
                    path = segment1,
                    color = LogoPrimaryEmerald,
                    style = Stroke(
                        width = 21f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            val p2 = progress2.value
            if (p2 > 0f) {
                segment2.reset()
                measure2.getSegment(0f, measure2.length * p2, segment2, true)
                drawPath(
                    path = segment2,
                    color = LogoBrightMint,
                    style = Stroke(
                        width = 21f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/**
 * Splash overlay animasi saat aplikasi dibuka (ala Threads),
 * lalu cross-fade mulus ke layar utama tanpa jeda panjang.
 */
@Composable
fun UConnectLaunchSplashOverlay(
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(true) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }

    LaunchedEffect(Unit) {
        delay(420L)
        launch {
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
        launch {
            textOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
        delay(980L)
        visible = false
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 320)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SplashMintBg),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedUConnectLogo(
                    modifier = Modifier.width(124.dp),
                    durationMillis = 760
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha.value
                        translationY = textOffsetY.value
                    }
                ) {
                    Text(
                        text = "U-Connect",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = SplashTitleEmerald,
                        letterSpacing = 0.3.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Connect. Discover. Experience.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SplashTaglineMuted
                    )
                }
            }
        }
    }
}

/**
 * Pull-to-Refresh dengan indikator logo U-Connect ala Threads:
 * - Saat ditarik ke bawah: garis logo tergambar mengikuti jarak tarikan.
 * - Saat memuat ulang: dua garis logo mengalir berulang secara halus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UConnectPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val state = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            UConnectPullToRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UConnectPullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val pullFraction = state.distanceFraction.coerceIn(0f, 1.35f)
    if (!isRefreshing && pullFraction <= 0.02f) return

    val infiniteTransition = rememberInfiniteTransition(label = "uconnect_ptr")
    val loopProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "uconnect_ptr_stroke"
    )
    val loopPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "uconnect_ptr_pulse"
    )

    val drawProgress = if (isRefreshing) {
        0.25f + (loopProgress * 0.75f)
    } else {
        pullFraction.coerceIn(0f, 1f)
    }

    val indicatorAlpha = if (isRefreshing) 1f else (pullFraction * 1.4f).coerceIn(0f, 1f)
    val indicatorOffsetY = if (isRefreshing) 18f else (pullFraction.coerceIn(0f, 1.2f) * 32f) - 14f
    val indicatorScale = if (isRefreshing) loopPulse else (0.78f + 0.22f * pullFraction.coerceIn(0f, 1f))

    val path1 = remember {
        PathParser().parsePathString("M91,33A40,40 0,1 0,90 91L109,71").toPath()
    }
    val path2 = remember {
        PathParser().parsePathString("M109,92A40,40 0,1 0,110 34L91,54").toPath()
    }
    val measure1 = remember(path1) { PathMeasure().apply { setPath(path1, false) } }
    val measure2 = remember(path2) { PathMeasure().apply { setPath(path2, false) } }
    val segment1 = remember { Path() }
    val segment2 = remember { Path() }

    Surface(
        modifier = modifier
            .padding(top = 8.dp)
            .graphicsLayer {
                alpha = indicatorAlpha
                translationY = indicatorOffsetY
                scaleX = indicatorScale
                scaleY = indicatorScale
            }
            .size(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .width(28.dp)
                    .aspectRatio(200f / 125f)
            ) {
                val sx = size.width / 200f
                val sy = size.height / 125f
                withTransform({
                    scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
                }) {
                    segment1.reset()
                    measure1.getSegment(0f, measure1.length * drawProgress, segment1, true)
                    drawPath(
                        path = segment1,
                        color = LogoPrimaryEmerald,
                        style = Stroke(width = 23f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    segment2.reset()
                    measure2.getSegment(0f, measure2.length * drawProgress, segment2, true)
                    drawPath(
                        path = segment2,
                        color = LogoBrightMint,
                        style = Stroke(width = 23f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
