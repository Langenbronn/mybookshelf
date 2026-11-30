package com.mybookshelf.app.ui.screens.people

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookBand
import com.mybookshelf.app.data.ReturnedBook
import kotlinx.datetime.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** One dot of the chart: a returned book, the day it was returned, and its level as a band position. */
private class ChartPoint(val book: ReturnedBook, val day: Int, val level: Float)

/**
 * Progress chart of one person: one dot per book they gave back.
 *  - left to right: the day the book was returned;
 *  - bottom to top: its level (book bands, Lilac at the bottom, Dark Red then Free reader / Adult at the top);
 *  - the dot has the band's color, FILLED if they finished the book, HOLLOW if not.
 * A level only known as an age group (estimated, e.g. "Lilac to Yellow") is drawn in the middle of its bands.
 * Books with an unknown level are not drawn (they are still in the list below the chart).
 * Tap a dot to see which book it is.
 */
@Composable
internal fun LevelChart(history: List<ReturnedBook>, modifier: Modifier = Modifier) {
    val points = remember(history) { history.mapNotNull(::toPoint) }
    var tapped by remember(history) { mutableStateOf<ReturnedBook?>(null) }
    val hiddenCount = history.size - points.size

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (points.isEmpty()) {
            Text(
                "No level is known for the books given back yet, so there is nothing to draw.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        ChartCanvas(points, tapped, onTap = { tapped = it })

        Legend()
        Text(
            tapped?.let { describe(it) } ?: "Tap a dot to see the book.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hiddenCount > 0) {
            Text(
                "$hiddenCount book${if (hiddenCount > 1) "s" else ""} with an unknown level not shown.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The drawing itself: axes, band labels, dates and dots. */
@Composable
private fun ChartCanvas(points: List<ChartPoint>, tapped: ReturnedBook?, onTap: (ReturnedBook?) -> Unit) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.background
    val noBandColor = MaterialTheme.colorScheme.onSurfaceVariant

    val scale = remember(points) { ChartScale.of(points) }
    val bandLabels = remember(scale) { scale.labelledBands() }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(240.dp)
            .pointerInput(points, scale) {
                detectTapGestures { tap ->
                    val layout = ChartLayout(size, scale, leftGutter = gutterFor(bandLabels.map { it.chartLabel }, measurer, labelStyle) + 8.dp.toPx(), density = this)
                    val hit = layout.positions(points).minByOrNull { (_, at) -> (at - tap).getDistance() }
                    onTap(hit?.takeIf { (_, at) -> (at - tap).getDistance() < 24.dp.toPx() }?.first?.book)
                }
            },
    ) {
        val layout = ChartLayout(
            IntSize(size.width.roundToInt(), size.height.roundToInt()),
            scale,
            leftGutter = gutterFor(bandLabels.map { it.chartLabel }, measurer, labelStyle) + 8.dp.toPx(),
            density = this,
        )

        // Hairline gridlines + band names on the left
        bandLabels.forEach { band ->
            val y = layout.y(band.ordinal.toFloat())
            drawLine(gridColor, Offset(layout.left, y), Offset(size.width, y), strokeWidth = 1f)
            val text = measurer.measure(band.chartLabel, labelStyle)
            drawText(text, topLeft = Offset(0f, y - text.size.height / 2f))
        }

        // First and last dates under the chart
        val first = measurer.measure(shortDate(scale.firstDay), labelStyle)
        val last = measurer.measure(shortDate(scale.lastDay), labelStyle)
        val dateTop = layout.bottom + 6.dp.toPx()
        drawText(first, topLeft = Offset(layout.left, dateTop))
        if (scale.lastDay != scale.firstDay) {
            drawText(last, topLeft = Offset(size.width - last.size.width, dateTop))
        }

        // Dots: band color, filled = finished, hollow = not finished, with a ring in the background color
        layout.positions(points).forEach { (point, at) ->
            val color = bandColor(point.level) ?: noBandColor
            val isTapped = point.book == tapped
            drawDot(at, color, filled = point.book.finished, ring = surfaceColor, outline = outlineColor, big = isTapped)
        }
    }
}

private fun DrawScope.drawDot(at: Offset, color: Color, filled: Boolean, ring: Color, outline: Color, big: Boolean) {
    val radius = (if (big) 8.dp else 6.dp).toPx()
    drawCircle(ring, radius + 2.dp.toPx(), at)                       // surface ring, keeps overlapping dots apart
    if (filled) {
        drawCircle(color, radius, at)
        drawCircle(outline, radius, at, style = Stroke(1.dp.toPx()))  // so a White band dot stays visible
    } else {
        drawCircle(color, radius - 1.dp.toPx(), at, style = Stroke(3.dp.toPx()))
    }
}

/** ● Finished   ○ Not finished */
@Composable
private fun Legend() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem("Finished") { drawCircle(color, size.minDimension / 2) }
        LegendItem("Not finished") {
            drawCircle(color, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun LegendItem(label: String, drawMark: DrawScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp), onDraw = drawMark)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- scales and positions

/** What the chart shows: from [firstDay] to [lastDay], and from band [lowBand] to band [highBand]. */
private data class ChartScale(val firstDay: Int, val lastDay: Int, val lowBand: Int, val highBand: Int) {

    /** The bands written on the left. Every band if there are few, otherwise one in two. */
    fun labelledBands(): List<BookBand> {
        val all = (lowBand..highBand).map { BookBand.entries[it] }
        return if (all.size <= 10) all else all.filterIndexed { i, _ -> i % 2 == 0 }
    }

    companion object {
        fun of(points: List<ChartPoint>): ChartScale {
            var low = floor(points.minOf { it.level }).toInt()
            var high = ceil(points.maxOf { it.level }).toInt()
            // Show at least 3 bands, so a single level doesn't fill the whole height
            while (high - low < 2) {
                if (low > 0) low--
                if (high - low < 2 && high < lastBandIndex) high++
                if (low == 0 && high == lastBandIndex) break
            }
            return ChartScale(points.minOf { it.day }, points.maxOf { it.day }, low, high)
        }
    }
}

/** Turns days and levels into pixels, for drawing and for finding the tapped dot. */
private class ChartLayout(size: IntSize, private val scale: ChartScale, leftGutter: Float, density: androidx.compose.ui.unit.Density) {
    private val dotSpace = with(density) { 12.dp.toPx() }
    val left = leftGutter + dotSpace
    private val right = size.width - dotSpace
    private val top = dotSpace
    val bottom = size.height - with(density) { 24.dp.toPx() }
    private val sameDayGap = with(density) { 18.dp.toPx() }

    fun x(day: Int): Float {
        val span = scale.lastDay - scale.firstDay
        return if (span == 0) (left + right) / 2 else left + (right - left) * (day - scale.firstDay) / span
    }

    fun y(level: Float): Float {
        val span = (scale.highBand - scale.lowBand).toFloat()
        return bottom - (bottom - top) * (level - scale.lowBand) / span
    }

    /** Where each dot goes. Dots on the same day and level are spread sideways so none is hidden. */
    fun positions(points: List<ChartPoint>): List<Pair<ChartPoint, Offset>> =
        points.groupBy { it.day to it.level }.values.flatMap { same ->
            same.mapIndexed { i, point ->
                val shift = (i - (same.size - 1) / 2f) * sameDayGap
                point to Offset(x(point.day) + shift, y(point.level))
            }
        }
}

private val lastBandIndex = BookBand.Adult.ordinal

/** Short band name for the left of the chart, to leave room for the dots. */
private val BookBand.chartLabel: String
    get() = if (this == BookBand.BeforeBands) "Before bands" else label

/** null if the level of this book is unknown. */
private fun toPoint(book: ReturnedBook): ChartPoint? {
    val bands = book.bands.filter { it != BookBand.Unknown }
    if (bands.isEmpty()) return null
    val day = runCatching { LocalDate.parse(book.returnedOn).toEpochDays() }.getOrNull() ?: return null
    return ChartPoint(book, day, bands.map { it.ordinal }.average().toFloat())
}

/** Color of the band nearest to [level], or null for bands without a color (before bands, free reader, adult). */
private fun bandColor(level: Float): Color? =
    BookBand.entries[level.roundToInt()].argb?.let { Color(it) }

private fun gutterFor(labels: List<String>, measurer: androidx.compose.ui.text.TextMeasurer, style: TextStyle): Float =
    labels.maxOfOrNull { measurer.measure(it, style).size.width }?.toFloat() ?: 0f

/** "3 Nov 2026" */
private fun shortDate(day: Int): String {
    val date = LocalDate.fromEpochDays(day)
    val month = date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "${date.dayOfMonth} $month ${date.year}"
}

/** "The Hobbit · Yellow (ORT 3) · finished · returned 2026-11-30" */
private fun describe(book: ReturnedBook): String = listOfNotNull(
    book.title,
    book.levelText.ifEmpty { null },
    if (book.finished) "finished" else "not finished",
    "returned ${book.returnedOn}",
).joinToString(" · ")
