package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ShiftCode
import com.example.data.partnerInitials
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Priority1Color
import com.example.ui.theme.Priority2Color
import com.example.ui.theme.Priority3Color
import com.example.ui.theme.Priority4Color

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.canvasBase)
            .drawBehind {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.aurora1, Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.10f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.12f, h * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.aurora3, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.22f),
                        radius = w * 0.82f
                    ),
                    radius = w * 0.82f,
                    center = Offset(w * 0.88f, h * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.aurora2, Color.Transparent),
                        center = Offset(w * 0.20f, h * 0.72f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.20f, h * 0.72f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.aurora4, Color.Transparent),
                        center = Offset(w * 0.84f, h * 0.84f),
                        radius = w * 0.80f
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.84f, h * 0.84f)
                )
            }
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    padding: Dp = 18.dp,
    isAi: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (isAi) {
        Brush.linearGradient(
            listOf(
                glass.glassAiSurface,
                glass.glassSurface.copy(alpha = (glass.glassSurface.alpha + 0.08f).coerceAtMost(1f))
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                glass.glassSurface.copy(alpha = (glass.glassSurface.alpha + 0.08f).coerceAtMost(1f)),
                glass.glassSurface.copy(alpha = (glass.glassSurface.alpha - 0.06f).coerceAtLeast(0.45f))
            )
        )
    }

    val baseMod = modifier
        .shadow(
            elevation = if (glass.isDark) 6.dp else 10.dp,
            shape = shape,
            ambientColor = glass.accentPrimary.copy(alpha = if (glass.isDark) 0.25f else 0.12f),
            spotColor = glass.accentPrimary.copy(alpha = if (glass.isDark) 0.25f else 0.12f)
        )
        .clip(shape)
        .background(bgBrush, shape)
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(glass.glassBorder, glass.glassBorder.copy(alpha = 0.2f))
            ),
            shape = shape
        )
    val clickableMod = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod

    Column(
        modifier = clickableMod.padding(padding),
        content = content
    )
}

@Composable
fun ShiftBadge(
    code: ShiftCode,
    modifier: Modifier = Modifier,
    showFullLabel: Boolean = false
) {
    val glass = LocalGlassPalette.current
    val (bg, fg) = glass.shiftColors(code)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.14f))
    ) {
        Text(
            text = if (showFullLabel) {
                if (code == ShiftCode.NONE) code.label else "${code.code} · ${code.label}"
            } else {
                code.code.ifBlank { "-" }
            },
            color = fg,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = if (showFullLabel) 12.dp else 9.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PartnerInitialsRow(
    partners: List<String>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 4
) {
    val glass = LocalGlassPalette.current
    if (partners.isEmpty()) {
        Text(
            text = "Partner belum diatur",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            modifier = modifier
        )
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        partners.take(maxVisible).forEach { name ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(glass.accentPrimary.copy(alpha = 0.16f))
                    .border(1.dp, glass.glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = partnerInitials(name),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.accentPrimary
                )
            }
        }
        val namesSummary = partners.joinToString(", ")
        Text(
            text = namesSummary,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
fun PriorityBadge(priority: Int) {
    val color = when (priority) {
        1 -> Priority1Color
        2 -> Priority2Color
        3 -> Priority3Color
        else -> Priority4Color
    }
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = "P$priority",
            color = color,
            style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PrayerArcGauge(
    progress: Float,
    nextName: String,
    nextTime: String,
    countdown: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val trackColor = glass.glassDivider
    val startGlow = Color(0xFFFFD67A)
    val midGlow = Color(0xFFFFB28A)
    val endGlow = glass.accentPrimary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
            val strokeWidth = 14.dp.toPx()
            val arcSize = minOf(size.width, (size.height - strokeWidth) * 2f)
            val left = (size.width - arcSize) / 2f
            val top = size.height - arcSize / 2f - strokeWidth / 2f
            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            val sweep = 180f * progress.coerceIn(0f, 1f)
            drawArc(
                brush = Brush.horizontalGradient(listOf(startGlow, midGlow, endGlow)),
                startAngle = 180f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Glowing sun/indicator orb at arc tip
            val angleRad = Math.toRadians((180.0 + sweep))
            val radius = arcSize / 2f
            val cx = left + radius + (radius * kotlin.math.cos(angleRad)).toFloat()
            val cy = top + radius + (radius * kotlin.math.sin(angleRad)).toFloat()
            drawCircle(
                color = endGlow.copy(alpha = 0.28f),
                radius = 12.dp.toPx(),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = 5.5.dp.toPx(),
                center = Offset(cx, cy)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 28.dp)
        ) {
            Text(
                text = "Menuju $nextName",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            Text(
                text = nextTime,
                style = MonoNumberStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = countdown,
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentPrimary
            )
        }
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    centerText: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 74.dp
) {
    val glass = LocalGlassPalette.current
    val track = glass.glassDivider
    val c1 = glass.accentPrimary
    val c2 = glass.accentSecondary
    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = 8.dp.toPx()
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(c1, c2, c1)),
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = centerText,
            style = MonoNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = glass.textPrimary
        )
    }
}

@Composable
fun CapsuleStreakChart(
    days: List<Pair<String, Boolean>>,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { (dayLabel, done) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(if (done) 44.dp else 18.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (done) {
                                Brush.verticalGradient(
                                    listOf(glass.accentSecondary, glass.accentPrimary)
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(glass.glassDivider, glass.glassDivider)
                                )
                            }
                        )
                )
                Text(
                    text = dayLabel,
                    style = MonoNumberStyle.copy(fontSize = 10.sp),
                    color = if (done) glass.textPrimary else glass.textSecondary
                )
            }
        }
    }
}

@Composable
fun AiBadge(text: String = "AI") {
    val glass = LocalGlassPalette.current
    Surface(
        color = glass.accentPrimary.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = glass.accentPrimary,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.accentPrimary
            )
        }
    }
}

@Composable
fun CustomConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Ya, Lanjutkan",
    cancelText: String = "Batal",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(cornerRadius = 28.dp, padding = 22.dp) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).testTag("dialog_cancel_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(cancelText)
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).testTag("dialog_confirm_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDestructive) MaterialTheme.colorScheme.error else glass.accentPrimary
                    )
                ) {
                    Text(confirmText)
                }
            }
        }
    }
}

data class ToastData(val message: String, val isError: Boolean = false)

@Composable
fun GlassToastBanner(
    toast: ToastData,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Surface(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .shadow(12.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = if (toast.isError) MaterialTheme.colorScheme.errorContainer else glass.glassNavSurface,
        border = BorderStroke(1.dp, glass.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (toast.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (toast.isError) MaterialTheme.colorScheme.error else glass.accentSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = toast.message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (toast.isError) MaterialTheme.colorScheme.onErrorContainer else glass.textPrimary
            )
        }
    }
}
