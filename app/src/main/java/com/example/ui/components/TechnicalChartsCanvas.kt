package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChartRange
import com.example.data.model.ChartStyle
import com.example.data.model.TechnicalAnalysisResult
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.IndicatorConfig
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicalChartsCanvas(
    analysis: TechnicalAnalysisResult,
    range: ChartRange,
    chartStyle: ChartStyle,
    indicators: IndicatorConfig,
    isIndex: Boolean,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val candles = analysis.candles
    if (candles.isEmpty()) return

    var selectedIndex by remember(candles) { mutableIntStateOf(candles.lastIndex) }
    val activeIdx = selectedIndex.coerceIn(0, candles.lastIndex)
    val activeCandle = candles[activeIdx]
    val isIntraday = range == ChartRange.ONE_DAY || range == ChartRange.ONE_WEEK

    val activeRsi = analysis.rsi14.getOrNull(activeIdx)
    val activeMacd = analysis.macdLine.getOrNull(activeIdx)
    val activeSignal = analysis.macdSignal.getOrNull(activeIdx)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, marketColors.cardBorder, RoundedCornerShape(20.dp))
            .testTag("technical_charts_container"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Interactive OHLC crosshair readout
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Formatters.formatCandleTimestamp(activeCandle.timestampSec, isIntraday),
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.cyan
                    )
                    Text(
                        text = "Vol ${Formatters.formatVolume(activeCandle.volume)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OhlcTag("O", Formatters.formatPrice(activeCandle.open, isIndex), marketColors.mutedText)
                    OhlcTag("H", Formatters.formatPrice(activeCandle.high, isIndex), marketColors.bullish)
                    OhlcTag("L", Formatters.formatPrice(activeCandle.low, isIndex), marketColors.bearish)
                    OhlcTag(
                        "C",
                        Formatters.formatPrice(activeCandle.close, isIndex),
                        if (activeCandle.close >= activeCandle.open) marketColors.bullish else marketColors.bearish
                    )
                    if (indicators.showRsi && activeRsi != null) {
                        OhlcTag("RSI", "%.1f".format(Locale.ENGLISH, activeRsi), marketColors.violet)
                    }
                    if (indicators.showMacd && activeMacd != null) {
                        OhlcTag("MACD", "%.2f".format(Locale.ENGLISH, activeMacd), marketColors.cyan)
                    }
                }
            }

            // Main price + overlay + volume canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(marketColors.surfaceElevated.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .pointerInput(candles) {
                        detectTapGestures { offset ->
                            if (candles.size > 1 && size.width > 0) {
                                val idx = ((offset.x / size.width) * (candles.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, candles.lastIndex)
                                selectedIndex = idx
                            }
                        }
                    }
                    .pointerInput(candles) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (candles.size > 1 && size.width > 0) {
                                val idx = ((change.position.x / size.width) * (candles.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, candles.lastIndex)
                                selectedIndex = idx
                            }
                        }
                    }
                    .testTag("price_technical_canvas")
            ) {
                val w = size.width
                val h = size.height
                val priceBottom = if (indicators.showVolume) h * 0.78f else h - 8.dp.toPx()
                val padTop = 10.dp.toPx()
                val priceHeight = (priceBottom - padTop).coerceAtLeast(10f)

                var minPrice = candles.minOf { it.low }
                var maxPrice = candles.maxOf { it.high }
                if (indicators.showBollingerBands) {
                    analysis.bollingerLower.filterNotNull().minOrNull()?.let { minPrice = min(minPrice, it) }
                    analysis.bollingerUpper.filterNotNull().maxOrNull()?.let { maxPrice = max(maxPrice, it) }
                }
                val span = (maxPrice - minPrice).takeIf { it > 1e-6 } ?: 1.0

                fun yForPrice(p: Double): Float {
                    val norm = ((p - minPrice) / span).toFloat()
                    return priceBottom - norm * priceHeight
                }

                // Horizontal reference grid lines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                for (step in 0..3) {
                    val gy = padTop + (priceHeight / 3f) * step
                    drawLine(
                        color = marketColors.chartGrid,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                val stepX = if (candles.size > 1) w / candles.size.toFloat() else w
                fun xForIndex(i: Int): Float = (i + 0.5f) * stepX

                // Bollinger bands envelope + lines
                if (indicators.showBollingerBands) {
                    drawNullableSeries(
                        values = analysis.bollingerUpper,
                        color = marketColors.indigo.copy(alpha = 0.75f),
                        strokeWidth = 1.3.dp.toPx(),
                        xForIndex = ::xForIndex,
                        yForValue = ::yForPrice
                    )
                    drawNullableSeries(
                        values = analysis.bollingerMiddle,
                        color = marketColors.mutedText.copy(alpha = 0.65f),
                        strokeWidth = 1.1.dp.toPx(),
                        xForIndex = ::xForIndex,
                        yForValue = ::yForPrice
                    )
                    drawNullableSeries(
                        values = analysis.bollingerLower,
                        color = marketColors.indigo.copy(alpha = 0.75f),
                        strokeWidth = 1.3.dp.toPx(),
                        xForIndex = ::xForIndex,
                        yForValue = ::yForPrice
                    )
                }

                // Volume histogram at bottom 22%
                if (indicators.showVolume) {
                    val maxVol = candles.maxOf { it.volume }.coerceAtLeast(1L)
                    val volTop = priceBottom + 6.dp.toPx()
                    val volHeight = (h - volTop).coerceAtLeast(4f)
                    val barW = max(2f, stepX * 0.6f)
                    candles.forEachIndexed { idx, c ->
                        val vh = (c.volume.toFloat() / maxVol.toFloat()) * volHeight
                        val barColor = if (c.close >= c.open) {
                            marketColors.bullish.copy(alpha = 0.35f)
                        } else {
                            marketColors.bearish.copy(alpha = 0.35f)
                        }
                        val cx = xForIndex(idx)
                        drawRect(
                            color = barColor,
                            topLeft = Offset(cx - barW / 2f, h - vh),
                            size = Size(barW, vh)
                        )
                    }
                }

                // Candlesticks vs Line/Area
                if (chartStyle == ChartStyle.CANDLESTICK) {
                    val bodyWidth = max(2.5f, stepX * 0.62f)
                    candles.forEachIndexed { idx, c ->
                        val cx = xForIndex(idx)
                        val color = if (c.close >= c.open) marketColors.bullish else marketColors.bearish
                        drawLine(
                            color = color,
                            start = Offset(cx, yForPrice(c.high)),
                            end = Offset(cx, yForPrice(c.low)),
                            strokeWidth = 1.3.dp.toPx()
                        )
                        val openY = yForPrice(c.open)
                        val closeY = yForPrice(c.close)
                        val topY = min(openY, closeY)
                        val rectH = max(2.dp.toPx(), abs(closeY - openY))
                        drawRect(
                            color = color,
                            topLeft = Offset(cx - bodyWidth / 2f, topY),
                            size = Size(bodyWidth, rectH)
                        )
                    }
                } else {
                    val linePath = Path()
                    val fillPath = Path()
                    val lastIsBullish = candles.last().close >= candles.first().close
                    val strokeColor = if (lastIsBullish) marketColors.bullish else marketColors.bearish
                    candles.forEachIndexed { idx, c ->
                        val cx = xForIndex(idx)
                        val cy = yForPrice(c.close)
                        if (idx == 0) {
                            linePath.moveTo(cx, cy)
                            fillPath.moveTo(cx, priceBottom)
                            fillPath.lineTo(cx, cy)
                        } else {
                            linePath.lineTo(cx, cy)
                            fillPath.lineTo(cx, cy)
                        }
                    }
                    fillPath.lineTo(xForIndex(candles.lastIndex), priceBottom)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(strokeColor.copy(alpha = 0.32f), strokeColor.copy(alpha = 0.01f))
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = strokeColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // EMA 9 & EMA 21 overlays
                if (indicators.showEmaOverlays) {
                    drawNullableSeries(
                        values = analysis.ema9,
                        color = marketColors.amber,
                        strokeWidth = 1.6.dp.toPx(),
                        xForIndex = ::xForIndex,
                        yForValue = ::yForPrice
                    )
                    drawNullableSeries(
                        values = analysis.ema21,
                        color = marketColors.cyan,
                        strokeWidth = 1.6.dp.toPx(),
                        xForIndex = ::xForIndex,
                        yForValue = ::yForPrice
                    )
                }

                // Active crosshair vertical cursor
                val cursorX = xForIndex(activeIdx)
                drawLine(
                    color = marketColors.cyan.copy(alpha = 0.6f),
                    start = Offset(cursorX, 0f),
                    end = Offset(cursorX, h),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            // Active legend row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (indicators.showEmaOverlays) {
                    LegendDot("EMA 9", marketColors.amber)
                    LegendDot("EMA 21", marketColors.cyan)
                }
                if (indicators.showBollingerBands) {
                    LegendDot("Bollinger (20,2)", marketColors.indigo)
                }
                if (indicators.showVolume) {
                    LegendDot("Volume", marketColors.bullish.copy(alpha = 0.7f))
                }
            }

            // RSI(14) panel
            if (indicators.showRsi && analysis.rsi14.any { it != null }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "RSI (14)",
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.violet
                        )
                        Text(
                            text = activeRsi?.let { "%.1f".format(Locale.ENGLISH, it) } ?: "—",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                activeRsi == null -> marketColors.mutedText
                                activeRsi >= 70.0 -> marketColors.bearish
                                activeRsi <= 30.0 -> marketColors.bullish
                                else -> marketColors.violet
                            }
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .background(marketColors.surfaceElevated.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    ) {
                        val w = size.width
                        val h = size.height
                        val stepX = if (candles.size > 1) w / candles.size.toFloat() else w
                        fun xForIndex(i: Int): Float = (i + 0.5f) * stepX
                        fun yForRsi(v: Double): Float = (h - ((v / 100.0).toFloat() * h)).coerceIn(0f, h)

                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        drawLine(marketColors.bearish.copy(alpha = 0.5f), Offset(0f, yForRsi(70.0)), Offset(w, yForRsi(70.0)), 1.dp.toPx(), pathEffect = dash)
                        drawLine(marketColors.bullish.copy(alpha = 0.5f), Offset(0f, yForRsi(30.0)), Offset(w, yForRsi(30.0)), 1.dp.toPx(), pathEffect = dash)
                        drawNullableSeries(
                            values = analysis.rsi14,
                            color = marketColors.violet,
                            strokeWidth = 1.8.dp.toPx(),
                            xForIndex = ::xForIndex,
                            yForValue = ::yForRsi
                        )
                    }
                }
            }

            // MACD(12,26,9) panel
            if (indicators.showMacd && analysis.macdLine.any { it != null }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "MACD (12, 26, 9)",
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.cyan
                        )
                        val macdText = if (activeMacd != null && activeSignal != null) {
                            "${"%.2f".format(Locale.ENGLISH, activeMacd)} / Sig ${"%.2f".format(Locale.ENGLISH, activeSignal)}"
                        } else "—"
                        Text(
                            text = macdText,
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.mutedText
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .background(marketColors.surfaceElevated.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    ) {
                        val w = size.width
                        val h = size.height
                        val stepX = if (candles.size > 1) w / candles.size.toFloat() else w
                        fun xForIndex(i: Int): Float = (i + 0.5f) * stepX

                        val allMacdValues = (analysis.macdLine + analysis.macdSignal + analysis.macdHistogram).filterNotNull()
                        val maxAbs = (allMacdValues.maxOfOrNull { abs(it) } ?: 1.0).coerceAtLeast(0.01)
                        val midY = h / 2f
                        fun yForMacd(v: Double): Float = (midY - ((v / maxAbs).toFloat() * (midY - 6.dp.toPx())))

                        drawLine(marketColors.chartGrid, Offset(0f, midY), Offset(w, midY), 1.dp.toPx())

                        val barW = max(2f, stepX * 0.55f)
                        analysis.macdHistogram.forEachIndexed { idx, hist ->
                            if (hist != null) {
                                val cx = xForIndex(idx)
                                val yVal = yForMacd(hist)
                                val top = min(midY, yVal)
                                val barH = max(1.5f, abs(yVal - midY))
                                val c = if (hist >= 0) marketColors.bullish.copy(alpha = 0.6f) else marketColors.bearish.copy(alpha = 0.6f)
                                drawRect(c, Offset(cx - barW / 2f, top), Size(barW, barH))
                            }
                        }

                        drawNullableSeries(
                            values = analysis.macdLine,
                            color = marketColors.cyan,
                            strokeWidth = 1.6.dp.toPx(),
                            xForIndex = ::xForIndex,
                            yForValue = ::yForMacd
                        )
                        drawNullableSeries(
                            values = analysis.macdSignal,
                            color = marketColors.amber,
                            strokeWidth = 1.5.dp.toPx(),
                            xForIndex = ::xForIndex,
                            yForValue = ::yForMacd
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNullableSeries(
    values: List<Double?>,
    color: Color,
    strokeWidth: Float,
    xForIndex: (Int) -> Float,
    yForValue: (Double) -> Float
) {
    val path = Path()
    var started = false
    values.forEachIndexed { idx, v ->
        if (v != null) {
            val x = xForIndex(idx)
            val y = yForValue(v)
            if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
        } else {
            started = false
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}

@Composable
private fun OhlcTag(label: String, value: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(50))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText
        )
    }
}
