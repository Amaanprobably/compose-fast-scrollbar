# Would a Modifier.Node rewrite be faster?

`Modifier.scrollbar` is a composable modifier: it uses `remember`, effects and `pointerInput`
inside a `@Composable` function. A rewrite as a `Modifier.Node` would skip that work when the
screen around the list recomposes. This benchmark measures the most such a rewrite could save.

## Short answer

For normal use, nothing you'd notice. Scrolling and dragging never recompose anything, so the
rewrite only matters when the screen around the list recomposes, and then only by about a tenth
of a millisecond per list. It only becomes a real cost in an extreme case: 20 lists side by side
on one screen, each with a bar, all recomposing on every frame.

## Results

Median of 3 rounds, 2,000 frames each, after 500 warm-up frames. Every frame recomposes the whole
screen while the list scrolls, with a content padding that changes each frame, so nothing can be
skipped.

| Lists on screen | No scrollbar | `Modifier.scrollbar` today | Empty `Modifier.Node` | Most a rewrite saves |
|---|---|---|---|---|
| 1 | 635.6 µs, 35.6 KB | 821.6 µs, 42.6 KB | 712.5 µs, 36.8 KB | **109 µs per frame** (0.65% of a 60 Hz frame), 5.7 KB |
| 20 | 8,325 µs, 550 KB | 11,714 µs, 1,267 KB | 8,394 µs, 567 KB | **3.3 ms per frame** (20% of a 60 Hz frame), 700 KB |

Times are per frame. Sizes are memory allocated per frame.

## How to read it

- **The empty node is the floor.** It takes the same parameters and redraws on every update but
  does no work, so no real rewrite can be cheaper. "Today" minus "empty node" is the most a
  rewrite could ever save, not what it would save.
- **One list: nothing you'd notice.** About 0.1 ms of a frame that takes over 800 µs, and much of
  it is run-to-run noise: the empty node alone moved by 100 µs between runs, while the memory,
  which doesn't vary, stayed at 5.7 KB.
- **Twenty lists, every frame: a real cost.** Each scrollbar allocates about 35 KB per
  recomposition, and at more than a megabyte per frame the garbage collector does the rest. It
  takes both conditions together: 20 lists on screen at once that each have a bar (a feed of
  carousels, say) and something recomposing that whole screen on every frame.
- **The worst case is deliberate.** Real screens recompose now and then, not 60 times a second,
  and nothing recomposes while a list scrolls or the thumb is dragged.

## What's planned

A full rewrite isn't worth it for the cases people actually hit, so it stays a "maybe" before
1.0. The cheaper first step is to find what those 35 KB per recomposition are and remember them,
which keeps the API and the code as they are.

## Setup

- Compose Fast Scrollbar 0.3.0, Compose Multiplatform 1.10.3, desktop JVM (JDK 21). 0.2.1
  measured the same: identical memory, and times within noise.
- `runComposeUiTest` on the test's frame clock. The lists sit side by side in a 1,200 × 800 dp
  row, each a `LazyColumn` of 10,000 text rows, scrolling 40 px per frame (down, then back up).
- Three modes: no scrollbar, the real `Modifier.scrollbar` (always visible, with a label and both
  accessibility actions), and an empty `Modifier.Node` stub with the same parameters.
- Time from `System.nanoTime()`. Memory from the JVM's per-thread allocation counters, summed over
  all threads.
- A phone will be slower in absolute terms, but the comparison between the three modes holds.

The benchmark is [NodeRewriteBenchmark.kt](scrollbar/src/desktopTest/kotlin/io/github/amaanprobably/scrollbar/NodeRewriteBenchmark.kt).
It's skipped in normal test runs. To run it, then read `scrollbar/build/node-benchmark.txt`:

```
./gradlew :scrollbar:desktopTest -Pbenchmark --tests "*NodeRewriteBenchmark*"
```
