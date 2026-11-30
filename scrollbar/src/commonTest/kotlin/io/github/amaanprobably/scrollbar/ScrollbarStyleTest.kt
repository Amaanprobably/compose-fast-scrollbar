package io.github.amaanprobably.scrollbar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** Styles compare by value and can be copied with changes, like Compose's own colors classes. */
class ScrollbarStyleTest {

    @Test
    fun stylesWithTheSameValuesAreEqual() {
        val first = ScrollbarDefaults.style(thumbSizing = ThumbSizing.Fixed(40.dp))
        val second = ScrollbarDefaults.style(thumbSizing = ThumbSizing.Fixed(40.dp))
        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertNotEquals(first, ScrollbarDefaults.style(thumbColor = Color.Red))
    }

    @Test
    fun copyChangesOnlyWhatIsPassed() {
        val original = ScrollbarDefaults.style()
        val copy = original.copy(pressedThumbColor = Color.Red)
        assertEquals(Color.Red, copy.pressedThumbColor)
        assertEquals(original, copy.copy(pressedThumbColor = original.pressedThumbColor))
        assertEquals(original.thumbSizing, copy.thumbSizing)
        assertEquals(original.visibility, copy.visibility)
    }

    @Test
    fun sizingAndTracksCompareByValue() {
        assertEquals(ThumbSizing.Fixed(40.dp), ThumbSizing.Fixed(40.dp))
        assertNotEquals(ThumbSizing.Fixed(40.dp), ThumbSizing.Fixed(48.dp))
        assertEquals(ThumbSizing.Proportional(minLength = 24.dp), ThumbSizing.Proportional(minLength = 24.dp))
        assertNotEquals(ThumbSizing.Proportional(), ThumbSizing.Proportional(smoothed = false))
        assertEquals(TrackAppearance.Line(thickness = 3.dp), TrackAppearance.Line(thickness = 3.dp))
        assertNotEquals(TrackAppearance.Line(), TrackAppearance.Line(extent = TrackExtent.UpToThumb))
    }

    @Test
    fun iconsAndImagesCompareTheirPainters() {
        val painter = ColorPainter(Color.Red)
        val size = DpSize(32.dp, 32.dp)
        assertEquals(ThumbAppearance.Icon(painter, size), ThumbAppearance.Icon(painter, size))
        assertNotEquals(ThumbAppearance.Icon(painter, size), ThumbAppearance.Icon(ColorPainter(Color.Blue), size))
        assertEquals(TrackAppearance.Image(painter, 8.dp), TrackAppearance.Image(painter, 8.dp))
        assertNotEquals(TrackAppearance.Image(painter, 8.dp), TrackAppearance.Image(painter, 9.dp))
    }

    @Test
    fun labelStylesCompareByValueAndCopy() {
        val original = ScrollbarLabelStyle()
        assertEquals(original, ScrollbarLabelStyle())
        val copy = original.copy(bubbleColor = Color.Black)
        assertEquals(Color.Black, copy.bubbleColor)
        assertEquals(original.textStyle, copy.textStyle)
        assertNotEquals(original, copy)
    }

    @Test
    fun negativeSizesAndDurationsAreRejected() {
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style(trackPadding = (-1).dp) }
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style(edgePadding = (-1).dp) }
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style(capsuleExtraLength = (-8).dp) }
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style(thumbThickness = Dp.Unspecified) }
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style(hideDelay = (-1).milliseconds) }
        assertFailsWith<IllegalArgumentException> { ScrollbarDefaults.style().copy(pressedThumbThickness = (-2).dp) }
        assertFailsWith<IllegalArgumentException> { ScrollbarLabelStyle(gap = (-1).dp) }
    }

    @Test
    fun zeroIsAllowed() {
        // A capsule with no thumb inside, a bar flush with the ends: odd, but drawable.
        ScrollbarDefaults.style(thumbThickness = 0.dp, trackPadding = 0.dp, edgePadding = 0.dp)
        ScrollbarLabelStyle(gap = 0.dp)
    }
}
