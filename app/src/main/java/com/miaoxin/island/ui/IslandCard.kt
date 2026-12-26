package com.miaoxin.island.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaoxin.island.data.Fmt
import com.miaoxin.island.data.SalaryConfig

/**
 * 灵动岛主体：收起时是一颗胶囊，展开时是完整薪资卡片。
 * 只做展示，交互由外层（悬浮窗 / 设置页预览）各自处理。
 */
@Composable
fun IslandCard(
    config: SalaryConfig,
    nowSecondOfDay: Double,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    val elapsed = config.elapsedWorkSeconds(nowSecondOfDay)
    val earned = config.perSecond * elapsed

    if (expanded) {
        ExpandedCard(config, nowSecondOfDay, earned, modifier)
    } else {
        CollapsedPill(config, earned, modifier)
    }
}

@Composable
private fun CollapsedPill(config: SalaryConfig, earned: Double, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .shadow(elevation = 14.dp, shape = CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF17171E), Color(0xFF0A0A0F))
                )
            )
            .border(1.dp, Brush.horizontalGradient(listOf(Color(0x26FFFFFF), Color(0x0AFFFFFF))), CircleShape)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PulseDot()
        Spacer(Modifier.width(7.dp))
        Text(
            text = Fmt.money(earned),
            color = TextMain,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "+" + Fmt.perSecond(config.perSecond),
            color = Accent,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ExpandedCard(
    config: SalaryConfig,
    nowSecondOfDay: Double,
    earned: Double,
    modifier: Modifier = Modifier
) {
    val progress = config.progress(nowSecondOfDay)
    val remain = config.secondsToOffWork(nowSecondOfDay)
    val amountText = Fmt.money(earned)
    val amountSize = when {
        amountText.length <= 7 -> 34.sp
        amountText.length <= 9 -> 28.sp
        amountText.length <= 11 -> 23.sp
        else -> 19.sp
    }

    Column(
        modifier = modifier
            .widthIn(min = 290.dp, max = 310.dp)
            .shadow(elevation = 20.dp, shape = RoundedCornerShape(28.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF191921), Color(0xFF0B0B10))
                )
            )
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x08FFFFFF))), RoundedCornerShape(28.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        // 标题行
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PulseDot(size = 6.dp)
            Spacer(Modifier.width(6.dp))
            Text("今日已赚", color = TextDim, fontSize = 11.sp, letterSpacing = 0.6.sp)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${(progress * 100).toInt()}%",
                color = Accent.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(6.dp))

        // 主金额
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "\u00a5",
                color = Accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = amountText,
                color = TextMain,
                fontSize = amountSize,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        Spacer(Modifier.height(12.dp))
        ProgressBar(progress)
        Spacer(Modifier.height(14.dp))

        // 三档速率
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("每秒", "\u00a5" + Fmt.perSecond(config.perSecond))
            Stat("每分钟", "\u00a5" + Fmt.money(config.perMinute))
            Stat("每小时", "\u00a5" + Fmt.compact(config.hourly))
        }

        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
        Spacer(Modifier.height(12.dp))

        // 底部状态
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = when {
                    config.isBeforeWork(nowSecondOfDay) -> "还没到点，先摸摸鱼"
                    config.isOffWork(nowSecondOfDay) -> "已下班，今天收工"
                    else -> "距下班"
                },
                color = TextDim,
                fontSize = 11.sp
            )
            Spacer(Modifier.width(6.dp))
            if (!config.isOffWork(nowSecondOfDay) && !config.isBeforeWork(nowSecondOfDay)) {
                Text(
                    text = Fmt.clock(remain),
                    color = Accent,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "目标 \u00a5" + Fmt.compact(config.dailyGoal),
                color = TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, color = TextDim, fontSize = 10.sp)
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            color = TextMain,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
        val h = size.height
        val r = h / 2f
        drawRoundRect(
            color = Color(0x1FFFFFFF),
            topLeft = Offset.Zero,
            size = Size(size.width, h),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
        )
        val w = (size.width * progress).coerceAtLeast(if (progress > 0f) h else 0f)
        if (w > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(AccentDim, Accent, Color(0xFF9BFFD9))),
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
            )
        }
    }
}

@Composable
private fun PulseDot(size: androidx.compose.ui.unit.Dp = 7.dp) {
    val transition = rememberInfiniteTransition(label = "dot")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "dotAlpha"
    )
    Canvas(modifier = Modifier.size(size + 6.dp)) {
        drawCircle(color = Accent.copy(alpha = alpha * 0.25f), radius = this.size.minDimension / 2f)
        drawCircle(color = Accent.copy(alpha = alpha), radius = this.size.minDimension / 2.6f)
        // 中心高光
        drawCircle(
            color = Color.White.copy(alpha = 0.5f * alpha),
            radius = this.size.minDimension / 9f,
            center = Offset(this.size.width / 2f - this.size.minDimension / 12f, this.size.height / 2f - this.size.minDimension / 12f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
