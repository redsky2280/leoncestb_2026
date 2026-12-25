package com.example.leoncestb

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val OpenBackground get() = AppTheme.background
private val OpenWhite = Color(0xFFF5F8FF)
private val OpenAccent get() = AppTheme.accent
private val OpenEmerald get() = AppTheme.focus
private val OpenMuted = Color(0xFF8C9BB2)

/**
 * Branded opening screen shown for about two seconds after launch:
 * the app mark, the LEONCE STB+ wordmark, and a short tagline, on a dark glow.
 */
@Composable
fun OpeningScreen() {
    var visible by remember { mutableStateOf(true) }
    var appeared by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appeared = true
        delay(4200)
        visible = false
    }

    val markScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.82f,
        animationSpec = tween(durationMillis = 900),
        label = "markScale"
    )
    val markAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "markAlpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 700, delayMillis = 350),
        label = "textAlpha"
    )
    val ruleWidth by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 800, delayMillis = 500),
        label = "ruleWidth"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 500))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OpenBackground)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x3310B981), Color.Transparent),
                        radius = 900f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {

                Image(
                    painter = painterResource(id = R.drawable.splash_icon),
                    contentDescription = null,
                    modifier = Modifier
                        .size(120.dp)
                        .graphicsLayer {
                            scaleX = markScale
                            scaleY = markScale
                            alpha = markAlpha
                        }
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha }
                ) {
                    Text(
                        "LEONCE",
                        color = OpenWhite,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 6.sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "STB+",
                        color = OpenAccent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 6.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .width(120.dp * ruleWidth)
                        .height(2.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(1.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, OpenEmerald, Color.Transparent)
                            )
                        )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    "IPTV  ·  MOVIES  ·  SERIES",
                    color = OpenMuted,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha }
                )
            }
        }
    }
}
