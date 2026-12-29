package com.nexvault.files.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.StorageCategory
import com.nexvault.files.domain.model.StorageSummary
import com.nexvault.files.ui.theme.NexVaultTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageBreakdownCard(
    summary: StorageSummary,
    onCategoryClick: (StorageCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = NexVaultTheme.extras
    var selectedCategory by remember { mutableStateOf<StorageCategory?>(null) }

    val animatedProgress by animateFloatAsState(
        targetValue = if (summary.totalBytes > 0L) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "donut_progress"
    )

    val usedPercent = (summary.usedFraction * 100f).toInt()
    val focusedUsage = selectedCategory?.let { cat ->
        summary.categories.find { it.category == cat }
    }

    ExecutiveCard(modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Interactive Donut Ring
                Box(
                    modifier = Modifier.size(124.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = extras.surfaceSubtle
                    Canvas(modifier = Modifier.size(112.dp)) {
                        val strokeWidth = 14.dp.toPx()
                        val diameter = minOf(size.width, size.height) - strokeWidth
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )

                        var startAngle = -90f
                        val nonZero = summary.categories.filter { it.bytes > 0L && it.fraction > 0.002f }
                        val gap = if (nonZero.size > 1) 2.2f else 0f

                        nonZero.forEach { usage ->
                            val rawSweep = (usage.fraction * 360f) * animatedProgress
                            val sweep = (rawSweep - gap).coerceAtLeast(1f)
                            val isSelected = selectedCategory == null || selectedCategory == usage.category
                            val color = Color(usage.category.colorHex).copy(alpha = if (isSelected) 1f else 0.25f)
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (selectedCategory == usage.category) strokeWidth + 3.dp.toPx() else strokeWidth,
                                    cap = StrokeCap.Butt
                                )
                            )
                            startAngle += rawSweep
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = focusedUsage?.let { FileUtils.formatBytes(it.bytes) } ?: "$usedPercent%",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = extras.textPrimary
                        )
                        Text(
                            text = focusedUsage?.category?.label ?: "Used",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Internal Storage",
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${FileUtils.formatBytes(summary.usedBytes)} of ${FileUtils.formatBytes(summary.totalBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(extras.accentTint)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${FileUtils.formatBytes(summary.freeBytes)} available",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (summary.isScanning) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Analyzing categories…",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.textTertiary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Horizontal Segmented Breakdown Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(extras.surfaceSubtle),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                summary.categories.filter { it.bytes > 0L }.forEach { usage ->
                    val weight = (usage.fraction * animatedProgress).coerceAtLeast(0.01f)
                    val active = selectedCategory == null || selectedCategory == usage.category
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(8.dp)
                            .background(
                                Color(usage.category.colorHex).copy(alpha = if (active) 1f else 0.25f)
                            )
                    )
                }
                val freeWeight = (1f - summary.usedFraction).coerceAtLeast(0.01f)
                Spacer(modifier = Modifier.weight(freeWeight))
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Category Legend Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                summary.categories.forEach { usage ->
                    val isSelected = selectedCategory == usage.category
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) Color(usage.category.colorHex).copy(alpha = 0.14f)
                                else extras.surfaceSubtle
                            )
                            .clickable {
                                if (isSelected) {
                                    selectedCategory = null
                                } else {
                                    selectedCategory = usage.category
                                    onCategoryClick(usage.category)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(usage.category.colorHex))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = usage.category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = extras.textPrimary
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = FileUtils.formatBytes(usage.bytes),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = extras.textSecondary
                        )
                    }
                }
            }
        }
    }
}
