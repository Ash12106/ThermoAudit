package de.rwth_aachen.phyphox.ui.auditor

import android.graphics.PointF
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun AuditorScreen(
    viewModel: AuditorViewModel,
    previewView: PreviewView // Passed in from the Fragment/Activity hosting CameraX
) {
    val uiState by viewModel.uiState.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Camera Preview Background
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Optical Flow Displacement Overlay (Heatmap)
        DisplacementOverlay(
            points = uiState.highDisplacementPoints,
            modifier = Modifier.fillMaxSize()
        )

        // Overlay UI components - Modern HUD Style
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Structural Health Gauge in a sleek container
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(16.dp)
                ) {
                    StructuralHealthGauge(
                        score = uiState.structuralHealthScore,
                        modifier = Modifier.size(120.dp)
                    )
                }
            }

            // Bottom: Z-Axis Line Graph in a sleek container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        text = "Z-Axis Vibration",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    ZAxisGraph(
                        history = uiState.zAxisHistory,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun DisplacementOverlay(points: List<PointF>, modifier: Modifier = Modifier) {
    // Pulsing animation for the heatmap effect
    val infiniteTransition = rememberInfiniteTransition(label = "heatmapPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Canvas(modifier = modifier) {
        for (point in points) {
            val radius = 50f
            val centerOffset = Offset(point.x, point.y)
            val brush = Brush.radialGradient(
                colors = listOf(
                    Color.Red.copy(alpha = pulseAlpha),
                    Color(0xFFFF5252).copy(alpha = pulseAlpha * 0.5f),
                    Color.Transparent
                ),
                center = centerOffset,
                radius = radius
            )
            drawCircle(
                brush = brush,
                radius = radius,
                center = centerOffset
            )
        }
    }
}

@Composable
fun StructuralHealthGauge(score: Float, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sweepAngle = 240f
            val startAngle = 150f
            val thickness = 24f

            // Draw modern background track
            drawArc(
                color = Color.DarkGray.copy(alpha = 0.6f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = thickness, cap = StrokeCap.Round),
                size = Size(size.width, size.height)
            )

            // Draw foreground arc with gradient based on score
            val scoreAngle = (score / 100f).coerceIn(0f, 1f) * sweepAngle
            val gaugeColor = when {
                score > 80f -> Color(0xFF00E676) // Neon Green
                score > 50f -> Color(0xFFFFEA00) // Neon Yellow
                else -> Color(0xFFFF1744) // Neon Red
            }

            drawArc(
                color = gaugeColor,
                startAngle = startAngle,
                sweepAngle = scoreAngle,
                useCenter = false,
                style = Stroke(width = thickness, cap = StrokeCap.Round),
                size = Size(size.width, size.height)
            )
        }

        // Text overlay inside gauge
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${score.toInt()}%",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "HEALTH",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ZAxisGraph(history: List<Float>, modifier: Modifier = Modifier) {
    if (history.isEmpty()) return

    Canvas(modifier = modifier) {
        val path = Path()
        val width = size.width
        val height = size.height

        val stepX = width / history.size.coerceAtLeast(1).toFloat()
        
        // Find min/max for dynamic scaling with some padding
        val maxZ = history.maxOrNull() ?: 10f
        val minZ = history.minOrNull() ?: -10f
        val range = (maxZ - minZ).takeIf { it > 0 } ?: 20f
        val paddingY = height * 0.1f

        history.forEachIndexed { index, zValue ->
            val x = index * stepX
            // Normalize z to canvas height, inverted Y
            val normalizedZ = (zValue - minZ) / range
            val y = (height - paddingY) - (normalizedZ * (height - 2 * paddingY))

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        // Draw glowing neon cyan line
        drawPath(
            path = path,
            color = Color(0xFF00E5FF).copy(alpha = 0.4f), // Glow
            style = Stroke(width = 8f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = Color(0xFF00E5FF), // Core
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
    }
}
