package com.amaanqureshi.scrollbar

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.amaanprobably.scrollbar.ScrollbarDefaults
import io.github.amaanprobably.scrollbar.ScrollbarEdge
import io.github.amaanprobably.scrollbar.ScrollbarLabel
import io.github.amaanprobably.scrollbar.ScrollbarLabelStyle
import io.github.amaanprobably.scrollbar.ScrollbarStyle
import io.github.amaanprobably.scrollbar.ScrollbarVisibility
import io.github.amaanprobably.scrollbar.ThumbAppearance
import io.github.amaanprobably.scrollbar.scrollbar
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

// 07 Playground: the original test bench, every option on one screen.

private enum class Demo(val title: String) {
    Column("Column"),
    Grid("Grid"),
    Row("Row"),
    Feed("Feed"),
    InsertAtTop("Insert at top"),
    TwoLists("Two lists"),
    Heavy("Heavy"),
}

private val itemCountOptions = listOf(5, 50, 10_000)

/** The library's default colors, for "Default colors". */
private val DefaultColorsStyle = ScrollbarDefaults.style()

/**
 * Options that only change what's passed to `Modifier.scrollbar`, toggled from the last chip row.
 *
 * - [passPadding]: on, the list's content padding is also passed to the scrollbar; off (the
 *   default), the scrollbar reads it from the list. Toggling it should change nothing, with or
 *   without "Padding", "Insets", "Reverse" and "RTL". Lists and grids only.
 * - [avoidInsets]: on (the default), the bar keeps clear of the system bars, cutouts and gesture
 *   zones the list draws behind. Off passes `WindowInsets(0)`: with "Edge-to-edge" on, the bar's
 *   end then runs under the gesture bar, and in landscape the bar sits under a side navigation bar.
 * - [enabled]: off, the bar is only an indicator. It still shows and fades while scrolling, but a
 *   drag or tap on the thumb goes to the list, the mouse doesn't highlight or preview, and the
 *   back gesture works over the thumb again.
 * - [swapList]: the Column demo switches to a second list state at the same spot, a 200-item list
 *   scrolled three quarters down. The thumb should appear there right away, not slide over from
 *   where the first list's thumb was, and still keep clear of the insets and padding.
 * - [interactionSource]: passed to every demo. The "Thumb:" text at the end of the row shows what
 *   it reports: "dragged" from grab to release (moving the bar included), "hovered" with a mouse
 *   over the thumb, and nothing for a quick tap, which goes to the row underneath.
 * - [defaultColors]: the library's own colors instead of the brand's: a 70% grey thumb that turns
 *   blue while held (on iOS it keeps its color and only widens), on light and dark themes
 *   alike.
 */
private data class ScrollbarOptions(
    val passPadding: Boolean = false,
    val avoidInsets: Boolean = true,
    val enabled: Boolean = true,
    val swapList: Boolean = false,
    val interactionSource: MutableInteractionSource = MutableInteractionSource(),
    val defaultColors: Boolean = false,
)

@Composable
private fun ScrollbarOptions.windowInsets(): WindowInsets =
    if (avoidInsets) ScrollbarDefaults.windowInsets else WindowInsets(0)

/** Deterministic pseudo-random size, so the demo looks the same on every run. */
private fun variableSize(index: Int, base: Int, spread: Int): Int = base + (index * 37 % spread)

/** Spreads the items over the letters A-Z, like a contact list sorted by name. */
private fun sectionLetter(itemIndex: Int, itemCount: Int): String {
    val letterIndex = (itemIndex.toLong() * 26 / itemCount.coerceAtLeast(1)).toInt().coerceIn(0, 25)
    return ('A' + letterIndex).toString()
}

@Composable
internal fun PlaygroundScreen(onBack: () -> Unit) {
    var demo by rememberSaveable { mutableStateOf(Demo.Column) }
    var itemCount by rememberSaveable { mutableIntStateOf(10_000) }
    var rightToLeft by rememberSaveable { mutableStateOf(false) }
    var reverseLayout by rememberSaveable { mutableStateOf(false) }
    var withPadding by rememberSaveable { mutableStateOf(false) }
    var showLabel by rememberSaveable { mutableStateOf(true) }
    var shortContainer by rememberSaveable { mutableStateOf(false) }
    var alwaysVisible by rememberSaveable {
        mutableStateOf(ScrollbarDefaults.style().visibility == ScrollbarVisibility.Always)
    }
    // Starts on the platform's own look: the capsule on Android, the bar on iOS and desktop.
    var barLook by rememberSaveable {
        mutableStateOf(ScrollbarDefaults.style().thumbAppearance == ThumbAppearance.Bar)
    }
    // On (the default), only the top is padded, like a typical app, so the list reaches the side
    // edges (the back gesture zones) and runs under the gesture bar. Off, safeContentPadding()
    // pads every side by the gesture zones too, which keeps the bar away from the back gesture.
    var edgeToEdge by rememberSaveable { mutableStateOf(true) }
    // Like StreetComplete's settings lists: the list still draws behind the side and bottom bars,
    // and only its items are padded clear of them, through contentPadding. Rotate to landscape with
    // 3-button navigation: the bar should sit beside the navigation bar, not under it. With
    // edge-to-edge off, safeContentPadding() already keeps the whole list clear, so it does nothing.
    var insetPadding by rememberSaveable { mutableStateOf(false) }
    // Long-press the thumb and drag it across to move the bar. A real app would persist this.
    var edge by rememberSaveable { mutableStateOf(ScrollbarEdge.End) }
    var options by remember { mutableStateOf(ScrollbarOptions()) }
    val onEdgeChange: (ScrollbarEdge) -> Unit = { edge = it }

    val brandStyle = brandScrollbarStyle(
        visibility = if (alwaysVisible) ScrollbarVisibility.Always else ScrollbarVisibility.AutoHide,
        thumbAppearance = if (barLook) ThumbAppearance.Bar else ThumbAppearance.Capsule,
    )
    val style = when {
        options.defaultColors -> {
            val defaults = DefaultColorsStyle
            brandStyle.copy(
                thumbColor = defaults.thumbColor,
                pressedThumbColor = defaults.pressedThumbColor,
                capsuleColor = defaults.capsuleColor,
            )
        }
        else -> brandStyle
    }
    val labelStyle = brandLabelStyle()
    val label = remember(showLabel, itemCount, labelStyle) {
        if (showLabel) ScrollbarLabel(style = labelStyle) { itemIndex -> sectionLetter(itemIndex, itemCount) } else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (edgeToEdge) Modifier else Modifier.safeContentPadding()),
    ) {
        // safeContentPadding() consumes the insets it pads, so DemoScreen's own top padding
        // doesn't add to it when edge-to-edge is off.
        DemoScreen(Showcase.Playground, onBack) {
            Controls(
                demo = demo, onDemo = { demo = it },
                itemCount = itemCount, onItemCount = { itemCount = it },
                rightToLeft = rightToLeft, onRightToLeft = { rightToLeft = it },
                reverseLayout = reverseLayout, onReverseLayout = { reverseLayout = it },
                withPadding = withPadding, onWithPadding = { withPadding = it },
                alwaysVisible = alwaysVisible, onAlwaysVisible = { alwaysVisible = it },
                showLabel = showLabel, onShowLabel = { showLabel = it },
                barLook = barLook, onBarLook = { barLook = it },
                shortContainer = shortContainer, onShortContainer = { shortContainer = it },
                edgeToEdge = edgeToEdge, onEdgeToEdge = { edgeToEdge = it },
                insetPadding = insetPadding, onInsetPadding = { insetPadding = it },
                options = options, onOptions = { options = it },
            )
            Spacer(Modifier.height(8.dp))

            val layoutDirection = if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                val demoModifier = Modifier
                    .fillMaxWidth()
                    .then(if (shortContainer) Modifier.height(160.dp) else Modifier.weight(1f))

                val insets = insetPadding && edgeToEdge
                when (demo) {
                    Demo.Column -> ColumnDemo(itemCount, reverseLayout, withPadding, insets, options, style, label, edge, onEdgeChange, demoModifier)
                    Demo.Grid -> GridDemo(itemCount, reverseLayout, withPadding, insets, options, style, label, edge, onEdgeChange, demoModifier)
                    Demo.Row -> RowDemo(itemCount, reverseLayout, withPadding, insets, options, style, label, edge, onEdgeChange, demoModifier)
                    Demo.Feed -> FeedDemo(reverseLayout, style, labelStyle, edge, onEdgeChange, demoModifier)
                    Demo.InsertAtTop -> InsertAtTopDemo(style, labelStyle, edge, onEdgeChange, demoModifier)
                    Demo.TwoLists -> TwoListsDemo(style, edge, onEdgeChange, demoModifier)
                    Demo.Heavy -> HeavyGridDemo(style, edge, onEdgeChange, demoModifier)
                }
            }
        }
    }
}

// The bar shows in the preview even with "Always visible" off: previews show it as always visible.
@Preview
@Composable
private fun PlaygroundPreview() {
    DemoTheme { PlaygroundScreen(onBack = {}) }
}

@Composable
private fun Controls(
    demo: Demo, onDemo: (Demo) -> Unit,
    itemCount: Int, onItemCount: (Int) -> Unit,
    rightToLeft: Boolean, onRightToLeft: (Boolean) -> Unit,
    reverseLayout: Boolean, onReverseLayout: (Boolean) -> Unit,
    withPadding: Boolean, onWithPadding: (Boolean) -> Unit,
    alwaysVisible: Boolean, onAlwaysVisible: (Boolean) -> Unit,
    showLabel: Boolean, onShowLabel: (Boolean) -> Unit,
    barLook: Boolean, onBarLook: (Boolean) -> Unit,
    shortContainer: Boolean, onShortContainer: (Boolean) -> Unit,
    edgeToEdge: Boolean, onEdgeToEdge: (Boolean) -> Unit,
    insetPadding: Boolean, onInsetPadding: (Boolean) -> Unit,
    options: ScrollbarOptions, onOptions: (ScrollbarOptions) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ChipRow {
            Demo.entries.forEach { option ->
                Chip(selected = demo == option, text = option.title, onClick = { onDemo(option) })
            }
        }
        ChipRow {
            itemCountOptions.forEach { option ->
                Chip(selected = itemCount == option, text = "$option items", onClick = { onItemCount(option) })
            }
        }
        ChipRow {
            Chip(selected = rightToLeft, text = "RTL", onClick = { onRightToLeft(!rightToLeft) })
            Chip(selected = reverseLayout, text = "Reverse", onClick = { onReverseLayout(!reverseLayout) })
            Chip(selected = withPadding, text = "Padding", onClick = { onWithPadding(!withPadding) })
            Chip(selected = alwaysVisible, text = "Always visible", onClick = { onAlwaysVisible(!alwaysVisible) })
            Chip(selected = showLabel, text = "Label", onClick = { onShowLabel(!showLabel) })
            Chip(selected = barLook, text = "Bar", onClick = { onBarLook(!barLook) })
            Chip(selected = shortContainer, text = "Short", onClick = { onShortContainer(!shortContainer) })
            Chip(selected = edgeToEdge, text = "Edge-to-edge", onClick = { onEdgeToEdge(!edgeToEdge) })
            Chip(selected = insetPadding, text = "Insets", onClick = { onInsetPadding(!insetPadding) })
        }
        ChipRow {
            Chip(
                selected = options.passPadding,
                text = "Pass padding",
                onClick = { onOptions(options.copy(passPadding = !options.passPadding)) },
            )
            Chip(
                selected = options.avoidInsets,
                text = "Avoid insets",
                onClick = { onOptions(options.copy(avoidInsets = !options.avoidInsets)) },
            )
            Chip(
                selected = options.enabled,
                text = "Enabled",
                onClick = { onOptions(options.copy(enabled = !options.enabled)) },
            )
            Chip(
                selected = options.swapList,
                text = "Swap list",
                onClick = { onOptions(options.copy(swapList = !options.swapList)) },
            )
            Chip(
                selected = options.defaultColors,
                text = "Default colors",
                onClick = { onOptions(options.copy(defaultColors = !options.defaultColors)) },
            )
            val dragged by options.interactionSource.collectIsDraggedAsState()
            val hovered by options.interactionSource.collectIsHoveredAsState()
            Text(
                text = when {
                    dragged -> "Thumb: dragged"
                    hovered -> "Thumb: hovered"
                    else -> "Thumb: idle"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun Chip(selected: Boolean, text: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Showcase.Playground.accent,
            selectedLabelColor = Showcase.Playground.onAccent,
        ),
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/**
 * The demo lists' content padding: 48dp at both ends of the scroll axis with "Padding", plus the
 * side and bottom system bars with "Insets", the way an edge-to-edge screen keeps its items clear
 * of them.
 */
@Composable
private fun demoPadding(withPadding: Boolean, insets: Boolean, isVertical: Boolean): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val system = when {
        insets -> WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues()
        else -> PaddingValues(0.dp)
    }
    val alongTheAxis: Dp = if (withPadding) 48.dp else 0.dp
    val alongVertical = if (isVertical) alongTheAxis else 0.dp
    val alongHorizontal = if (isVertical) 0.dp else alongTheAxis
    return PaddingValues(
        start = system.calculateStartPadding(layoutDirection) + alongHorizontal,
        top = system.calculateTopPadding() + alongVertical,
        end = system.calculateEndPadding(layoutDirection) + alongHorizontal,
        bottom = system.calculateBottomPadding() + alongVertical,
    )
}

@Composable
private fun Cell(text: String, modifier: Modifier) {
    Box(
        modifier = modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ColumnDemo(
    itemCount: Int,
    reverseLayout: Boolean,
    withPadding: Boolean,
    insets: Boolean,
    options: ScrollbarOptions,
    style: ScrollbarStyle,
    label: ScrollbarLabel?,
    edge: ScrollbarEdge,
    onEdgeChange: (ScrollbarEdge) -> Unit,
    modifier: Modifier,
) {
    // Two states at the same call site, for "Swap list".
    val firstState = rememberLazyListState()
    val secondState = rememberLazyListState(initialFirstVisibleItemIndex = 150)
    val listState = if (options.swapList) secondState else firstState
    val shownCount = if (options.swapList) 200 else itemCount
    val padding = demoPadding(withPadding, insets, isVertical = true)
    LazyColumn(
        state = listState,
        reverseLayout = reverseLayout,
        contentPadding = padding,
        modifier = modifier.scrollbar(
            listState,
            edge = edge,
            enabled = options.enabled,
            contentPadding = padding.takeIf { options.passPadding },
            windowInsets = options.windowInsets(),
            style = style,
            label = label,
            interactionSource = options.interactionSource,
            onEdgeChange = onEdgeChange,
        ),
    ) {
        items(shownCount, key = { it }) { index ->
            Cell(
                text = "${sectionLetter(index, shownCount)} · Item $index",
                modifier = Modifier.fillMaxWidth().height(variableSize(index, base = 40, spread = 90).dp),
            )
        }
    }
}

@Composable
private fun GridDemo(
    itemCount: Int,
    reverseLayout: Boolean,
    withPadding: Boolean,
    insets: Boolean,
    options: ScrollbarOptions,
    style: ScrollbarStyle,
    label: ScrollbarLabel?,
    edge: ScrollbarEdge,
    onEdgeChange: (ScrollbarEdge) -> Unit,
    modifier: Modifier,
) {
    val gridState = rememberLazyGridState()
    val padding = demoPadding(withPadding, insets, isVertical = true)
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        reverseLayout = reverseLayout,
        contentPadding = padding,
        modifier = modifier.scrollbar(
            gridState,
            edge = edge,
            enabled = options.enabled,
            contentPadding = padding.takeIf { options.passPadding },
            windowInsets = options.windowInsets(),
            style = style,
            label = label,
            interactionSource = options.interactionSource,
            onEdgeChange = onEdgeChange,
        ),
    ) {
        // Full-span header: the awkward case for the items-per-line estimate.
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Cell(
                text = "Header (full span)",
                modifier = Modifier.fillMaxWidth().height(64.dp),
            )
        }
        items(itemCount, key = { it }) { index ->
            Cell(
                text = "${sectionLetter(index, itemCount)}\n$index",
                modifier = Modifier.fillMaxWidth().height(variableSize(index / 3, base = 64, spread = 60).dp),
            )
        }
    }
}

@Composable
private fun RowDemo(
    itemCount: Int,
    reverseLayout: Boolean,
    withPadding: Boolean,
    insets: Boolean,
    options: ScrollbarOptions,
    style: ScrollbarStyle,
    label: ScrollbarLabel?,
    edge: ScrollbarEdge,
    onEdgeChange: (ScrollbarEdge) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val padding = demoPadding(withPadding, insets, isVertical = false)
    LazyRow(
        state = listState,
        reverseLayout = reverseLayout,
        contentPadding = padding,
        modifier = modifier.scrollbar(
            listState,
            edge = edge,
            enabled = options.enabled,
            contentPadding = padding.takeIf { options.passPadding },
            windowInsets = options.windowInsets(),
            style = style,
            label = label,
            interactionSource = options.interactionSource,
            onEdgeChange = onEdgeChange,
        ),
    ) {
        items(itemCount, key = { it }) { index ->
            Cell(
                text = "${sectionLetter(index, itemCount)}\n$index",
                modifier = Modifier.width(variableSize(index, base = 70, spread = 80).dp).fillMaxSize(),
            )
        }
    }
}

private const val FEED_PAGE_SIZE = 30
private const val FEED_TOTAL = 300

/**
 * Simulates an infinite feed: 30 more items arrive 600 ms after you get near the end.
 * With Reverse on it behaves like a chat: newest at the bottom, older pages load at the top.
 */
@Composable
private fun FeedDemo(
    reverseLayout: Boolean,
    style: ScrollbarStyle,
    labelStyle: ScrollbarLabelStyle,
    edge: ScrollbarEdge,
    onEdgeChange: (ScrollbarEdge) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    var loadedCount by remember { mutableStateOf(FEED_PAGE_SIZE) }
    val hasMore = loadedCount < FEED_TOTAL
    val label = remember(labelStyle) {
        ScrollbarLabel(sectionHaptics = false, style = labelStyle) { index -> "Page ${index / FEED_PAGE_SIZE + 1}" }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastVisible ->
                if (lastVisible != null && lastVisible >= loadedCount - 5 && loadedCount < FEED_TOTAL) {
                    delay(600.milliseconds)
                    loadedCount += FEED_PAGE_SIZE
                }
            }
    }

    LazyColumn(
        state = listState,
        reverseLayout = reverseLayout,
        modifier = modifier.scrollbar(
            listState, edge = edge, hasMore = hasMore, style = style, label = label,
            onEdgeChange = onEdgeChange,
        ),
    ) {
        items(loadedCount, key = { it }) { index ->
            Cell(
                text = "Post $index",
                modifier = Modifier.fillMaxWidth().height(variableSize(index, base = 60, spread = 80).dp),
            )
        }
    }
}