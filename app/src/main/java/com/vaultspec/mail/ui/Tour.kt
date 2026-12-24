package com.vaultspec.mail.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * A short guided look around the mailbox, as on the web (web/src/ui/Tour.tsx): the page dims, one real part of the app
 * is lifted out of it, and a card says what it does. Steps may set the app up first (open the drawer, open a message);
 * a stop whose part never shows is skipped. Back or Skip ends it.
 */
class TourStep(val title: String, val text: String, val target: ((Map<String, Rect>) -> Rect?)? = null, val before: () -> Unit = {})

/** Where the parts the tour points at are on screen, in root coordinates. [reveal] scrolls one into view. */
class TourTargets {
    val rects = mutableStateMapOf<String, Rect>()
    var reveal by mutableStateOf<String?>(null)
}

val LocalTour = staticCompositionLocalOf<TourTargets?> { null }

/** Marks a part of the app the tour can point at; scrolled into view when the tour asks for it (Settings, low in the drawer). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTour.current ?: return@composed Modifier
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    DisposableEffect(targets, key) { onDispose { targets.rects.remove(key) } }
    val wanted = targets.reveal == key
    LaunchedEffect(wanted) { if (wanted) { delay(250); requester.bringIntoView() } }
    Modifier.bringIntoViewRequester(requester).onGloballyPositioned { targets.rects[key] = it.boundsInRoot() }
}

/** All the marked parts whose key starts with [prefix], as one outline. */
fun Map<String, Rect>.around(prefix: String): Rect? =
    filterKeys { it.startsWith(prefix) }.values.filter { it.width > 1f && it.height > 1f }
        .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }

/** Whether this mailbox has had its tour on this phone. */
object TourSeen {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("tour", Context.MODE_PRIVATE)
    fun get(context: Context, who: String) = prefs(context).getBoolean("seen.v1.$who", false)
    fun set(context: Context, who: String) = prefs(context).edit().putBoolean("seen.v1.$who", true).apply()
}

private val Ease = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun TourOverlay(steps: List<TourStep>, targets: TourTargets, onDone: () -> Unit) {
    val p = Palette
    val density = LocalDensity.current
    val reduced = reducedMotion()
    var i by remember { mutableIntStateOf(0) }
    var dir by remember { mutableIntStateOf(1) }
    var hole by remember { mutableStateOf<Rect?>(null) }
    var ready by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(Size.Zero) }
    var cardHeight by remember { mutableIntStateOf(0) }
    val now by rememberUpdatedState(steps)
    val done by rememberUpdatedState(onDone)
    val pad = with(density) { 6.dp.toPx() }
    val focus = remember { FocusRequester() }

    fun onScreen(r: Rect) = r.width > 1f && r.height > 1f && r.right > origin.x && r.bottom > origin.y &&
        r.left < origin.x + area.width && r.top < origin.y + area.height
    // Kept inside the screen, so the ring around a part at the edge shows whole
    val edge = with(density) { 4.dp.toPx() }
    fun place(r: Rect) = Rect(maxOf(edge, r.left - origin.x - pad), maxOf(edge, r.top - origin.y - pad),
                              minOf(area.width - edge, r.right - origin.x + pad), minOf(area.height - edge, r.bottom - origin.y + pad))

    BackHandler { done() }

    // Set up the stop, wait for its part to show (a drawer slides in, a message opens) and follow it while it settles
    LaunchedEffect(i) {
        val step = now[i]
        ready = false
        step.before()
        val find = step.target
        if (find == null) { hole = null; ready = true; return@LaunchedEffect }
        delay(320)
        val started = System.currentTimeMillis()
        while (true) {
            val r = find(targets.rects)?.takeIf(::onScreen)
            if (r != null) { hole = place(r); ready = true; break }
            if (System.currentTimeMillis() - started > 1400) {
                val next = i + dir
                if (next in now.indices) i = next else done()
                return@LaunchedEffect
            }
            delay(40)
        }
        repeat(20) { delay(40); find(targets.rects)?.takeIf(::onScreen)?.let { hole = place(it) } }
    }
    LaunchedEffect(ready, i) { if (ready) runCatching { focus.requestFocus() } }

    val spec = if (reduced) snap<Float>() else tween(450, easing = Ease)
    val centre = Rect(area.width / 2, area.height / 2, area.width / 2, area.height / 2)
    val target = hole ?: centre
    val l by animateFloatAsState(target.left, spec, label = "l")
    val t by animateFloatAsState(target.top, spec, label = "t")
    val r by animateFloatAsState(target.right, spec, label = "r")
    val b by animateFloatAsState(target.bottom, spec, label = "b")
    val cardAlpha by animateFloatAsState(if (ready) 1f else 0f, if (reduced) snap() else tween(200), label = "card")
    val ring = p.accentText
    val paper = p.background

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot(); area = Size(it.size.width.toFloat(), it.size.height.toFloat()) }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawBehind {
                drawRect(Color(0xFF0A101E).copy(alpha = 0.56f))
                if (hole != null && r - l > 1f) {
                    // The same corners as the cards it lifts out, growing with each ring around it
                    val corner = Radius.medium.toPx()
                    drawRoundRect(Color.Black, Offset(l, t), Size(r - l, b - t), CornerRadius(corner), blendMode = BlendMode.Clear)
                    drawRoundRect(paper, Offset(l - 1.dp.toPx(), t - 1.dp.toPx()), Size(r - l + 2.dp.toPx(), b - t + 2.dp.toPx()), CornerRadius(corner + 1.dp.toPx()), style = Stroke(2.dp.toPx()))
                    drawRoundRect(ring, Offset(l - 3.dp.toPx(), t - 3.dp.toPx()), Size(r - l + 6.dp.toPx(), b - t + 6.dp.toPx()), CornerRadius(corner + 3.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
            },
    ) {
        // The page underneath can't be touched while the tour is on. This sits under the card, not around it: a blocker
        // around it would also swallow a finger's small movements on the card's buttons, which cancels their taps.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture { while (true) { val e = awaitPointerEvent(); e.changes.forEach { it.consume() }; if (e.changes.none { it.pressed }) break } }
        })
        val step = steps[i]
        val last = i == steps.lastIndex
        val margin = with(density) { 16.dp.toPx() }
        val gap = with(density) { 14.dp.toPx() }
        val cardW = minOf(maxWidth - 32.dp, 360.dp)
        val cardWpx = with(density) { cardW.toPx() }
        val h = hole
        val (x, y) = if (h == null) Pair((area.width - cardWpx) / 2, (area.height - cardHeight) / 2)
            else {
                val x = h.left.coerceIn(margin, maxOf(margin, area.width - cardWpx - margin))
                when {
                    area.height - h.bottom - gap >= cardHeight + margin -> x to h.bottom + gap
                    h.top - gap >= cardHeight + margin -> x to h.top - gap - cardHeight
                    area.width - h.right - gap >= cardWpx + margin -> (h.right + gap) to h.top.coerceIn(margin, maxOf(margin, area.height - cardHeight - margin))
                    else -> x to area.height - cardHeight - margin * 2
                }
            }
        val shape = RoundedCornerShape(Radius.large)
        Column(
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.width(cardW)
                .graphicsLayer { alpha = cardAlpha }
                .onSizeChanged { cardHeight = it.height }
                .clip(shape).background(p.background).border(1.dp, p.outline, shape)
                .semantics { paneTitle = "Tour of Mail"; liveRegion = LiveRegionMode.Polite }
                .focusRequester(focus).focusable(),
        ) {
            Box(Modifier.fillMaxWidth().height(6.dp).securityTint(p.tint))
            Column(Modifier.padding(start = Space.lg, end = Space.sm, top = Space.sm, bottom = Space.lg)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1} of ${steps.size}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = p.muted)
                    IconButton(done) { Icon(Ph.X, "End the tour", Modifier.size(18.dp), tint = p.muted) }
                }
                Column(Modifier.padding(end = Space.sm)) {
                    Text(step.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Text(step.text, style = MaterialTheme.typography.bodyMedium, color = p.body, modifier = Modifier.padding(top = Space.sm))
                    Row(Modifier.padding(top = Space.lg, bottom = Space.lg).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (n in steps.indices) Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (n <= i) p.text else p.raised))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        if (i > 0) SecondaryButton("Back", Ph.ArrowLeft, { dir = -1; i -= 1 }, Modifier.weight(1f))
                        else SecondaryButton("Skip", null, done, Modifier.weight(1f))
                        PrimaryButton(if (last) "Done" else if (i == 0) "Show me" else "Next", null, { dir = 1; if (last) done() else i += 1 }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
