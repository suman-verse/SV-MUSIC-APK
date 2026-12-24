package moe.rukamori.archivetune.ui.component

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.settings.SettingsAnimations
import moe.rukamori.archivetune.ui.theme.LocalDisableAnimations
import moe.rukamori.archivetune.ui.theme.LocalYumaColors
import kotlin.math.cos
import kotlin.math.sin

const val DONATION_UPI_ID = "sumanverse@nyes"
const val DONATION_PAYEE_NAME = "SUMAN KUNDU"

private val DonationEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val DonationOuterRadius = 30.dp
private val DonationInnerRadius = 24.dp
private val DonationBezelPadding = 6.dp
private val QrOuterRadius = 26.dp
private val QrInnerRadius = 18.dp
private val QrBezelPadding = 8.dp

fun buildUpiPaymentUri(): Uri =
    Uri.Builder()
        .scheme("upi")
        .authority("pay")
        .appendQueryParameter("pa", DONATION_UPI_ID)
        .appendQueryParameter("pn", DONATION_PAYEE_NAME)
        .appendQueryParameter("cu", "INR")
        .appendQueryParameter("tn", "Support SV Music")
        .build()

fun openUpiPayment(context: Context) {
    val upiIntent = Intent(Intent.ACTION_VIEW, buildUpiPaymentUri())
    try {
        val chooser = Intent.createChooser(upiIntent, context.getString(R.string.donation_pay_upi))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.donation_no_upi_app, Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, R.string.donation_no_upi_app, Toast.LENGTH_SHORT).show()
    }
}

fun copyUpiId(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", DONATION_UPI_ID))
        Toast.makeText(context, R.string.donation_copied, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Ambient dual-orb radial mesh matching AboutIdentityCard's visual language.
 * Respects [LocalDisableAnimations] for reduced-motion accessibility.
 */
@Composable
private fun Modifier.donationAmbientSurface(
    shape: RoundedCornerShape,
    baseColor: Color,
    orbIntensity: Float,
): Modifier {
    val isDark = isSystemInDarkTheme()
    val disableAnimations = LocalDisableAnimations.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val blendMode = if (isDark) BlendMode.Plus else BlendMode.SrcOver

    val time =
        if (disableAnimations) {
            0.9f
        } else {
            val transition = rememberInfiniteTransition(label = "donationAmbientGlow")
            val animated by transition.animateFloat(
                initialValue = 0f,
                targetValue = (2 * Math.PI).toFloat(),
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 14000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "donationGlowPhase",
            )
            animated
        }

    val spot1Alpha = (if (isDark) 0.34f else 0.22f) * orbIntensity
    val spot2Alpha = (if (isDark) 0.30f else 0.20f) * orbIntensity

    return this
        .clip(shape)
        .drawWithCache {
            val spot1X = size.width * (0.20f + 0.22f * cos(time))
            val spot1Y = size.height * (0.12f + 0.14f * sin(time))

            val spot2X = size.width * (0.82f + 0.16f * sin(time + 1.6f))
            val spot2Y = size.height * (0.88f + 0.12f * cos(time + 1.6f))

            val spot1Brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            primaryColor.copy(alpha = spot1Alpha),
                            primaryColor.copy(alpha = spot1Alpha * 0.35f),
                            Color.Transparent,
                        ),
                    center = Offset(spot1X, spot1Y),
                    radius = size.maxDimension * 0.85f,
                )

            val spot2Brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            tertiaryColor.copy(alpha = spot2Alpha),
                            tertiaryColor.copy(alpha = spot2Alpha * 0.35f),
                            Color.Transparent,
                        ),
                    center = Offset(spot2X, spot2Y),
                    radius = size.maxDimension * 0.90f,
                )

            val topSheen =
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (isDark) 0.07f else 0.35f),
                    0.35f to Color.Transparent,
                )

            onDrawBehind {
                drawRect(color = baseColor)
                drawRect(brush = spot1Brush, blendMode = blendMode)
                drawRect(brush = spot2Brush, blendMode = blendMode)
                drawRect(brush = topSheen)
            }
        }
}

/**
 * Double-bezel (Doppelrand) QR showcase frame with pure geometric viewfinder ticks.
 * The inner plate stays pure white in all themes for instant camera scanning.
 */
@Composable
private fun DonationQrShowcase(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    val outerShape = RoundedCornerShape(QrOuterRadius)
    val innerShape = RoundedCornerShape(QrInnerRadius)
    val outerFill =
        if (isDark) {
            Color.White.copy(alpha = 0.07f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
        }
    val outerStroke =
        if (isDark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        }

    Box(
        modifier =
            modifier
                .size(size)
                .aspectRatio(1f)
                .clip(outerShape)
                .background(outerFill, outerShape)
                .border(1.dp, outerStroke, outerShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(QrBezelPadding)
                    .clip(innerShape)
                    .background(Color.White, innerShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.donation_upi_qr),
                contentDescription = stringResource(R.string.donation_qr_content_desc),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Geometric corner viewfinder accents centered in the 8.dp bezel gap.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.dp.toPx()
            val inset = 4.dp.toPx()
            val radius = (QrOuterRadius - 4.dp).toPx()
            val leg = radius + 12.dp.toPx()
            val tickColor = accent.copy(alpha = if (isDark) 0.72f else 0.58f)
            val stroke =
                Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )

            val w = this.size.width
            val h = this.size.height

            // Top-left
            drawPath(
                Path().apply {
                    moveTo(inset, inset + leg)
                    lineTo(inset, inset + radius)
                    quadraticTo(inset, inset, inset + radius, inset)
                    lineTo(inset + leg, inset)
                },
                color = tickColor,
                style = stroke,
            )
            // Top-right
            drawPath(
                Path().apply {
                    moveTo(w - inset - leg, inset)
                    lineTo(w - inset - radius, inset)
                    quadraticTo(w - inset, inset, w - inset, inset + radius)
                    lineTo(w - inset, inset + leg)
                },
                color = tickColor,
                style = stroke,
            )
            // Bottom-left
            drawPath(
                Path().apply {
                    moveTo(inset, h - inset - leg)
                    lineTo(inset, h - inset - radius)
                    quadraticTo(inset, h - inset, inset + radius, h - inset)
                    lineTo(inset + leg, h - inset)
                },
                color = tickColor,
                style = stroke,
            )
            // Bottom-right
            drawPath(
                Path().apply {
                    moveTo(w - inset - leg, h - inset)
                    lineTo(w - inset - radius, h - inset)
                    quadraticTo(w - inset, h - inset, w - inset, h - inset - radius)
                    lineTo(w - inset, h - inset - leg)
                },
                color = tickColor,
                style = stroke,
            )
        }
    }
}

/**
 * Tactile tap-to-copy UPI ID pill with animated confirmation state and haptic feedback.
 */
@Composable
private fun DonationUpiPill(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()
    val disableAnimations = LocalDisableAnimations.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!disableAnimations && isPressed) 0.96f else 1f,
        animationSpec = SettingsAnimations.pressSpring(),
        label = "upiPillScale",
    )

    val containerColor =
        if (copied) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.85f else 0.95f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.055f)
        }
    val borderColor =
        if (copied) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.65f)
        }
    val contentColor =
        if (copied) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    val copyDesc = stringResource(R.string.donation_copy_content_desc)
    val copiedShort = stringResource(R.string.donation_copied_short)
    val accessibilityLabel = if (copied) copiedShort else "$DONATION_UPI_ID. $copyDesc"

    Row(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(containerColor, CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        copyUpiId(context)
                        copied = true
                    },
                )
                .semantics(mergeDescendants = true) { contentDescription = accessibilityLabel }
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                if (disableAnimations) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(180, easing = DonationEaseOut)) + scaleIn(initialScale = 0.92f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.92f))
                }
            },
            label = "upiPillContent",
        ) { isCopied ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (isCopied) stringResource(R.string.donation_copied_short) else DONATION_UPI_ID,
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCopied) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.08f)
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(if (isCopied) R.drawable.check else R.drawable.copy),
                        contentDescription = null,
                        tint = if (isCopied) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Full-width "button-in-button" pill CTA with a flush trailing circular launch badge.
 */
@Composable
private fun DonationPayCtaButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val disableAnimations = LocalDisableAnimations.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (!disableAnimations && isPressed) 0.975f else 1f,
        animationSpec = SettingsAnimations.pressSpring(),
        label = "payCtaScale",
    )
    val arrowShift by animateFloatAsState(
        targetValue = if (!disableAnimations && isPressed) 2f else 0f,
        animationSpec = SettingsAnimations.pressSpring(),
        label = "payCtaArrowShift",
    )

    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(primary, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { role = Role.Button }
                .padding(start = 22.dp, end = 8.dp),
        contentAlignment = Alignment.Center,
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
                    painter = painterResource(R.drawable.ic_donate),
                    contentDescription = null,
                    tint = onPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.donation_pay_upi),
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.1.sp,
                        ),
                    color = onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(onPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_forward),
                    contentDescription = null,
                    tint = onPrimary,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                rotationZ = -45f
                                translationX = arrowShift
                                translationY = -arrowShift
                            },
                )
            }
        }
    }
}

@Composable
private fun DonationBadgeIcon(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors =
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                            ),
                    ),
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    shape = CircleShape,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_donate),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DonationDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val disableAnimations = LocalDisableAnimations.current
    var entered by remember { mutableStateOf(disableAnimations) }

    LaunchedEffect(Unit) {
        entered = true
    }

    val entryProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (disableAnimations) 0 else 280, easing = DonationEaseOut),
        label = "donationDialogEntry",
    )

    val outerShape = RoundedCornerShape(DonationOuterRadius)
    val innerShape = RoundedCornerShape(DonationInnerRadius)
    val outerShellColor =
        if (isDark) {
            Color.White.copy(alpha = 0.08f)
        } else {
            Color.White.copy(alpha = 0.55f)
        }
    val outerBorderColor =
        if (isDark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        }
    val innerBaseColor =
        if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        }
    val cancelDesc = stringResource(android.R.string.cancel)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 392.dp)
                    .graphicsLayer {
                        alpha = entryProgress
                        val scale = 0.94f + (0.06f * entryProgress)
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - entryProgress) * 18.dp.toPx()
                    }
                    .clip(outerShape)
                    .background(outerShellColor, outerShape)
                    .border(1.dp, outerBorderColor, outerShape)
                    .padding(DonationBezelPadding),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .donationAmbientSurface(
                            shape = innerShape,
                            baseColor = innerBaseColor,
                            orbIntensity = 1f,
                        )
                        .border(
                            width = 1.dp,
                            color =
                                if (isDark) {
                                    Color.White.copy(alpha = 0.08f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                },
                            shape = innerShape,
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        DonationBadgeIcon()
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.donation_title),
                                style =
                                    MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.donation_scan_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClick = onDismiss,
                                )
                                .semantics { contentDescription = cancelDesc },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.09f else 0.06f),
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                DonationQrShowcase(size = 224.dp)

                Spacer(Modifier.height(16.dp))

                DonationUpiPill()

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.donation_message),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 20.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )

                Spacer(Modifier.height(22.dp))

                DonationPayCtaButton(
                    onClick = {
                        openUpiPayment(context)
                        onDismiss()
                    },
                )

                Spacer(Modifier.height(4.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(
                        text = stringResource(R.string.donation_later),
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun DonationSupportCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalYumaColors.current
    val isDark = isSystemInDarkTheme()
    val outerShape = RoundedCornerShape(DonationOuterRadius)
    val innerShape = RoundedCornerShape(DonationInnerRadius)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(outerShape)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.40f),
                    outerShape,
                )
                .border(1.dp, colors.glassBorder, outerShape)
                .padding(DonationBezelPadding),
    ) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .donationAmbientSurface(
                        shape = innerShape,
                        baseColor = colors.glassBackground,
                        orbIntensity = 0.85f,
                    )
                    .padding(20.dp),
        ) {
            val isWide = maxWidth >= 480.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    DonationQrShowcase(size = 180.dp)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DonationBadgeIcon()
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = stringResource(R.string.donation_title),
                                    style =
                                        MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.25).sp,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.donation_scan_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.donation_message),
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 20.sp,
                                ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        DonationUpiPill()

                        Spacer(Modifier.height(2.dp))

                        DonationPayCtaButton(onClick = { openUpiPayment(context) })
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DonationBadgeIcon()
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.donation_title),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.donation_scan_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    DonationQrShowcase(size = 196.dp)

                    Spacer(Modifier.height(16.dp))

                    DonationUpiPill()

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.donation_message),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 20.sp,
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )

                    Spacer(Modifier.height(20.dp))

                    DonationPayCtaButton(onClick = { openUpiPayment(context) })
                }
            }
        }
    }
}
