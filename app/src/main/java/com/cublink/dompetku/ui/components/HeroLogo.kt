package com.cublink.dompetku.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cublink.dompetku.R
import com.cublink.dompetku.data.local.UserSettings

private val invert = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

/** Logo kartu saldo (Beranda dan Aset): ukuran sama, berputar 3D dan melayang. */
@Composable
fun HeroLogo(settings: UserSettings, modifier: Modifier = Modifier, onClick: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wolf3d")
    val rotY by transition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wolfRotY"
    )
    val rotX by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wolfRotX"
    )
    val floatY by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wolfFloatY"
    )
    Box(
        modifier = modifier
            .size(92.dp)
            .graphicsLayer {
                rotationY = rotY
                rotationX = rotX
                translationY = floatY
                cameraDistance = 12f * density
            }
            .clip(CircleShape)
            .then(onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            settings.logoPhoto.isNotBlank() -> AsyncImage(
                model = settings.logoPhoto,
                contentDescription = "Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            settings.logoEmoji.isNotBlank() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (settings.logoColor != 0L) Color(settings.logoColor).copy(alpha = 0.22f)
                        else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) { Text(settings.logoEmoji, fontSize = 52.sp) }
            else -> Image(
                painter = painterResource(id = R.drawable.ic_dompetku_logo),
                contentDescription = "Logo",
                colorFilter = if (settings.lightTheme) invert else null,
                modifier = Modifier.fillMaxSize().alpha(0.24f)
            )
        }
    }
}
