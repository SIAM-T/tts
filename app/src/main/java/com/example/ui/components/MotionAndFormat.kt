package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

private val usSymbols = DecimalFormatSymbols(Locale.US)
private val moneyFormatter = DecimalFormat("#,##0.00", usSymbols)

fun formatMoney(amount: Double, currencySymbol: String, showPlus: Boolean = false): String {
    val absFormatted = moneyFormatter.format(abs(amount))
    return when {
        amount < -0.0001 -> "-$currencySymbol$absFormatted"
        showPlus && amount > 0.0001 -> "+$currencySymbol$absFormatted"
        else -> "$currencySymbol$absFormatted"
    }
}

fun formatNumber(value: Double, decimals: Int = 1): String {
    return String.format(Locale.US, "%.${decimals}f", value)
}

fun performHapticTap(context: Context, enabled: Boolean, heavy: Boolean = false) {
    if (!enabled) return
    try {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val duration = if (heavy) 65L else 18L
            val amp = if (heavy) VibrationEffect.DEFAULT_AMPLITUDE else 65
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amp))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(if (heavy) 65L else 18L)
        }
    } catch (_: Exception) { }
}

/**
 * Springy tactile press effect for cards, chips, and buttons.
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounce_scale"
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
            onClick = onClick
        )
}

/**
 * Subtle diagonal sheen effect for hero financial cards.
 */
fun Modifier.subtleGlassSheen(
    sheenColor: Color = Color.White,
    maxAlpha: Float = 0.08f
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "glass_sheen")
    val progress by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_progress"
    )
    this.drawWithContent {
        drawContent()
        val xCenter = size.width * progress
        val bandWidth = size.width * 0.45f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    sheenColor.copy(alpha = maxAlpha),
                    Color.Transparent
                ),
                start = Offset(xCenter - bandWidth, 0f),
                end = Offset(xCenter + bandWidth, size.height)
            )
        )
    }
}

/**
 * Subtle atmospheric light theme gradient backdrop for financial clarity.
 */
fun Modifier.ambientFinancialBackdrop(): Modifier = this.drawBehind {
    drawRect(color = BackgroundLight)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF10B981).copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.88f, size.height * 0.07f),
            radius = size.maxDimension * 0.46f
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF2563EB).copy(alpha = 0.07f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.12f, size.height * 0.18f),
            radius = size.maxDimension * 0.42f
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF7C3AED).copy(alpha = 0.04f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.78f, size.height * 0.82f),
            radius = size.maxDimension * 0.45f
        )
    )
}

/**
 * Animated live pulse status dot for active financial headers.
 */
@Composable
fun AnimatedPulseDot(
    color: Color,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "pulse_dot")
    val haloScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_scale"
    )
    val haloAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_alpha"
    )

    Box(
        modifier = modifier.size(size * 2),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = haloScale
                    scaleY = haloScale
                    alpha = haloAlpha
                }
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Staggered entrance animation for cards and sections.
 */
@Composable
fun StaggeredReveal(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it / 8 }
            ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Smoothly animated numeric money readout using tabular monospace figures.
 */
@Composable
fun AnimatedMoneyText(
    targetAmount: Double,
    currencySymbol: String,
    showPlus: Boolean = false,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    modifier: Modifier = Modifier,
    style: TextStyle = TabularNumberStyle
) {
    val animatedVal by animateFloatAsState(
        targetValue = targetAmount.toFloat(),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "money_roll"
    )
    Text(
        text = formatMoney(animatedVal.toDouble(), currencySymbol, showPlus),
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
