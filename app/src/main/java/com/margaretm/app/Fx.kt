package com.margaretm.app

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================================
//  Fx.kt  -  the "feel" of the app.  Eight effects, each a small reusable piece:
//
//   1. Liquid / gooey morphing  -> GooeyLayer, GooeyIndicator (nav bubble), GooeyMenu (blobs that melt out of a button)
//   2. 3D tilt + magnetic hover -> Modifier.live(...)   (cards lean toward the finger and are gently pulled to it)
//   3. Shared-element transition-> ExpandState / ExpandHost / Modifier.expandSource (a thumbnail grows into a full page)
//   4. Glassmorphism            -> Modifier.glass(), GlassPanel (frosted panel with a blurred copy of the backdrop)
//   5. Spotlight / border glow  -> Modifier.live(glow = true)   (a light follows the finger across the card and its border)
//   6. Scroll parallax/scrubbing-> ScrollFxState + Modifier.scrollFx()  (items rotate, scale and assemble as you scroll)
//   7. Animated mesh gradients  -> MeshGradient, drawMeshBlobs, ProvideClock (slow lava-lamp colour)
//   8. Spring drag & snap       -> SpringSheet (flick-able bottom sheet), FlickCard (throw a page away), vertex snapping in Shape Lab
//
//  Gooey blur and backdrop blur need Android 12+ (API 31). On older phones everything still works, just without the blur.
// =====================================================================================
private const val TWO_PI = 6.2831855f

// ---------------------------------------------------------------- 7. mesh gradient + shared clock
/** One slow clock (0..2pi, 24 s) shared by every animated backdrop, so glass panels line up with the mesh behind them. */
val LocalClock = compositionLocalOf<State<Float>?> { null }
@Composable fun ProvideClock(content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "clock").animateFloat(0f, TWO_PI, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "clk")
    CompositionLocalProvider(LocalClock provides t, content = content)
}

/** Soft coloured blobs that drift in loops (integer frequencies, so the loop is seamless). colors[0] is the base. */
fun DrawScope.drawMeshBlobs(colors: List<Color>, t: Float, w: Float, h: Float) {
    drawRect(colors[0], Offset.Zero, Size(w, h))
    val r = maxOf(w, h) * .70f
    for (i in 1 until colors.size) {
        val fx = (1 + i % 2).toFloat(); val fy = (1 + (i * 2) % 3).toFloat(); val ph = i * 1.7f
        val c = Offset(w * (.5f + .45f * sin(t * fx + ph)), h * (.5f + .45f * cos(t * fy + ph * 1.3f)))
        drawCircle(Brush.radialGradient(listOf(colors[i], colors[i].copy(alpha = 0f)), c, r), r, c)
    }
}
@Composable fun MeshGradient(colors: List<Color>, modifier: Modifier = Modifier) {
    val clock = LocalClock.current
    Canvas(modifier) { drawMeshBlobs(colors, clock?.value ?: 0f, size.width, size.height) }
}
/** What the full-screen backdrop looks like, so frosted panels can paint the same colours behind themselves. */
class MeshInfo(val colors: List<Color>, val w: Float, val h: Float)
val LocalMesh = compositionLocalOf<MeshInfo?> { null }

// ---------------------------------------------------------------- 4. glass
/** Translucent frosted look with a bright rim. Works anywhere. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strength: Float = 1f, tint: Color = Color.White): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(tint.copy(alpha = .34f * strength), tint.copy(alpha = .12f * strength))))
    .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .85f), Color.White.copy(alpha = .08f), Color.White.copy(alpha = .45f))), shape)

/** Real frosted glass: paints a blurred copy of the app backdrop behind its content (blur needs Android 12+; older phones get the clear glass). */
@Composable fun GlassPanel(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(24.dp), content: @Composable BoxScope.() -> Unit) {
    val mesh = LocalMesh.current; val clock = LocalClock.current
    var pos by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.clip(shape).onGloballyPositioned { pos = it.positionInRoot() }) {
        if (mesh != null) Canvas(Modifier.matchParentSize().then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(18.dp) else Modifier)) {
            translate(-pos.x, -pos.y) { drawMeshBlobs(mesh.colors, clock?.value ?: 0f, mesh.w, mesh.h) }
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .36f), Color.White.copy(alpha = .16f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .9f), Color.White.copy(alpha = .1f), Color.White.copy(alpha = .5f))), shape))
        content()
    }
}

// ---------------------------------------------------------------- 2 + 5. tilt, magnetic pull, spotlight, border glow
/**
 * Makes a card feel alive. While a finger is on it the card leans toward the finger in 3D (tilt), slides a little
 * toward it (magnetic pull) and a soft spotlight + glowing border follow the finger (spotlight). Does not steal taps.
 * [idle] adds a slow roaming light so the card sparkles even when nobody is touching it.
 */
fun Modifier.live(accent: Color = Color.White, tilt: Boolean = true, glow: Boolean = true, maxDeg: Float = 8f, corner: Float = 20f, idle: Boolean = false): Modifier = composed {
    val clock = LocalClock.current
    var w by remember { mutableFloatStateOf(1f) }; var h by remember { mutableFloatStateOf(1f) }
    var tx by remember { mutableFloatStateOf(.5f) }; var ty by remember { mutableFloatStateOf(.5f) }
    var down by remember { mutableStateOf(false) }
    val sx by animateFloatAsState(tx, spring(dampingRatio = .75f, stiffness = 260f), label = "lx")
    val sy by animateFloatAsState(ty, spring(dampingRatio = .75f, stiffness = 260f), label = "ly")
    val on by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = .9f, stiffness = 220f), label = "lon")
    this.onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f); h = it.height.toFloat().coerceAtLeast(1f) }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    val c = e.changes.firstOrNull()
                    if (c != null && c.pressed) { tx = (c.position.x / w).coerceIn(0f, 1f); ty = (c.position.y / h).coerceIn(0f, 1f); down = true } else down = false
                }
            }
        }
        .graphicsLayer {
            if (tilt) {
                rotationY = (sx - .5f) * 2f * maxDeg * on
                rotationX = -(sy - .5f) * 2f * maxDeg * on
                translationX = (sx - .5f) * 2f * 7.dp.toPx() * on          // magnetic pull
                translationY = (sy - .5f) * 2f * 7.dp.toPx() * on
                cameraDistance = 14f * density
            }
        }
        .drawWithContent {
            drawContent()
            if (!glow) return@drawWithContent
            val cx: Float; val cy: Float; val a: Float
            if (on > .01f) { cx = sx * size.width; cy = sy * size.height; a = on }
            else if (idle && clock != null) { val t = clock.value; cx = size.width * (.5f + .5f * sin(t * 2f)); cy = size.height * (.5f + .5f * cos(t * 3f)); a = .5f }
            else return@drawWithContent
            val c = Offset(cx, cy); val rad = size.maxDimension * .8f
            clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner.dp.toPx()))) }) {
                drawRect(Brush.radialGradient(listOf(accent.copy(alpha = .28f * a), Color.Transparent), c, rad))
            }
            drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .95f * a), accent.copy(alpha = .6f * a), Color.Transparent), c, rad * .75f),
                cornerRadius = CornerRadius(corner.dp.toPx()), style = Stroke(width = 2.5.dp.toPx()))
        }
}

// ---------------------------------------------------------------- 1. liquid / gooey morphing
/** Everything drawn inside melts together where shapes touch (blur + alpha threshold, the classic "gooey" filter). Android 12+. */
@Composable fun GooeyLayer(modifier: Modifier = Modifier, blurPx: Float = 22f, content: @Composable BoxScope.() -> Unit) {
    val fx = if (Build.VERSION.SDK_INT >= 31) Modifier.graphicsLayer { renderEffect = gooeyEffect(blurPx); compositingStrategy = CompositingStrategy.Offscreen } else Modifier
    Box(modifier.then(fx), content = content)
}
@RequiresApi(31) private fun gooeyEffect(r: Float): androidx.compose.ui.graphics.RenderEffect {
    val blur = android.graphics.RenderEffect.createBlurEffect(r, r, Shader.TileMode.DECAL)
    val m = ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 18f, -1785f))
    return android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m), blur).asComposeRenderEffect()
}

/** A bubble that slides to the chosen tab: a fast head and a slow tail that stretch apart and snap back together like a droplet. */
@Composable fun GooeyIndicator(index: Int, count: Int, modifier: Modifier = Modifier, color: Color = Color.White) {
    val lead = remember { Animatable(index.toFloat()) }; val tail = remember { Animatable(index.toFloat()) }
    LaunchedEffect(index) {
        launch { lead.animateTo(index.toFloat(), spring(dampingRatio = .7f, stiffness = 500f)) }
        launch { tail.animateTo(index.toFloat(), spring(dampingRatio = .8f, stiffness = 110f)) }
    }
    GooeyLayer(modifier, blurPx = 14f) {
        Canvas(Modifier.fillMaxSize()) {
            val cw = size.width / count; val cy = size.height / 2f; val r = minOf(cw * .36f, size.height * .34f)
            val stretch = abs(lead.value - tail.value).coerceAtMost(1.5f)
            drawCircle(color, r, Offset((lead.value + .5f) * cw, cy))
            drawCircle(color, r * (.92f - .12f * stretch).coerceAtLeast(.62f), Offset((tail.value + .5f) * cw, cy))
        }
    }
}

/** A round button that releases little blobs when tapped. The blobs stay stuck to it with liquid necks, then pop free to their spots. */
@Composable fun GooeyMenu(items: List<Pair<String, () -> Unit>>, color: Color, modifier: Modifier = Modifier, onToggle: (Boolean) -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    val p by animateFloatAsState(if (open) 1f else 0f, spring(dampingRatio = .52f, stiffness = 170f), label = "gm")
    val d = LocalDensity.current
    val box = 220.dp; val rMain = 28.dp; val rItem = 24.dp; val reach = 118.dp; val pad = 8.dp
    Box(modifier.size(box)) {
        GooeyLayer(Modifier.fillMaxSize(), blurPx = 20f) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width - rMain.toPx() - pad.toPx(), size.height - rMain.toPx() - pad.toPx())
                drawCircle(color, rMain.toPx(), c)
                items.forEachIndexed { i, _ ->
                    val a = Math.toRadians(180.0 + 90.0 * i / (items.size - 1).coerceAtLeast(1))
                    drawCircle(color, rItem.toPx() * (.35f + .65f * p.coerceIn(0f, 1f)), Offset(c.x + (cos(a) * reach.toPx() * p).toFloat(), c.y + (sin(a) * reach.toPx() * p).toFloat()))
                }
            }
        }
        items.forEachIndexed { i, it ->
            val a = Math.toRadians(180.0 + 90.0 * i / (items.size - 1).coerceAtLeast(1))
            Box(Modifier.size(rItem * 2).offset {
                val bx = with(d) { box.toPx() }; val cx = bx - with(d) { (rMain + pad).toPx() }; val cy = cx
                IntOffset((cx + (cos(a) * with(d) { reach.toPx() } * p - with(d) { rItem.toPx() }).toFloat()).roundToInt(), (cy + (sin(a) * with(d) { reach.toPx() } * p - with(d) { rItem.toPx() }).toFloat()).roundToInt())
            }.graphicsLayer { alpha = p.coerceIn(0f, 1f) }.clickable(enabled = p > .6f) { open = false; onToggle(false); it.second() }, Alignment.Center) {
                Text(it.first, fontSize = 22.sp)
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = pad, bottom = pad).size(rMain * 2).graphicsLayer { rotationZ = p * 135f }
            .clip(CircleShape).clickable { open = !open; onToggle(open) }, Alignment.Center) {
            Text("+", fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------------------------------------------------------- 6. scroll-driven parallax and scrubbing
class ScrollFxState(val scroll: ScrollState) { var viewportH by mutableIntStateOf(1); var viewportTop by mutableFloatStateOf(0f) }
val LocalScrollFx = compositionLocalOf<ScrollFxState?> { null }

/** Put on the scrolling column so children know where the viewport is. */
fun Modifier.scrollViewport(s: ScrollFxState): Modifier = this.onGloballyPositioned { s.viewportH = it.size.height.coerceAtLeast(1); s.viewportTop = it.positionInRoot().y }

/**
 * Items assemble as they scroll into view (they start tilted, shrunk and off to one side, then settle flat) and
 * fade/shrink slightly as they leave at the top. [index] alternates the side they come from.
 */
fun Modifier.scrollFx(index: Int = 0): Modifier = composed {
    val s = LocalScrollFx.current
    if (s == null) this else {
        var top by remember { mutableFloatStateOf(1e6f) }      // item's top edge in content coordinates (constant while scrolling)
        var h by remember { mutableFloatStateOf(1f) }
        this.onGloballyPositioned { top = it.positionInRoot().y + s.scroll.value; h = it.size.height.toFloat().coerceAtLeast(1f) }
            .graphicsLayer {
                val vp = s.viewportH.toFloat()
                val y = top - s.scroll.value - s.viewportTop            // distance below the top of the viewport
                val e = FastOutSlowInEasing.transform(((vp - y) / (vp * .28f)).coerceIn(0f, 1f))
                val dir = if (index % 2 == 0) -1f else 1f
                val exit = (-y / h).coerceIn(0f, 1f)
                val sc = (.86f + .14f * e) * (1f - .06f * exit)
                alpha = (e * (1f - .5f * exit)).coerceIn(0f, 1f)
                scaleX = sc; scaleY = sc
                rotationZ = dir * 7f * (1f - e); rotationX = 26f * (1f - e)
                translationX = dir * 60f * (1f - e); translationY = 70f * (1f - e)
                cameraDistance = 14f * density
            }
    }
}

// ---------------------------------------------------------------- 8. spring physics: sheet + flick card
/**
 * A bottom sheet you can drag and flick. It follows the finger, then springs to open or closed carrying your throw velocity.
 * The caller positions it (e.g. Modifier.align(BottomCenter)). [full] is the open height; [peek] is how much shows when closed.
 */
@Composable fun SpringSheet(open: Boolean, onOpenChange: (Boolean) -> Unit, peek: Dp, full: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val maxPx = with(density) { (full - peek).toPx() }
    val off = remember { Animatable(maxPx) }
    val scope = rememberCoroutineScope()
    val spec = spring<Float>(dampingRatio = .62f, stiffness = 380f)
    LaunchedEffect(open, maxPx) { off.animateTo(if (open) 0f else maxPx, spec) }
    val drag = rememberDraggableState { d -> scope.launch(start = CoroutineStart.UNDISPATCHED) { off.snapTo((off.value + d).coerceIn(-24f, maxPx)) } }
    Box(modifier.fillMaxWidth().height(full).offset { IntOffset(0, off.value.roundToInt()) }
        .draggable(drag, Orientation.Vertical, onDragStopped = { v ->
            val target = when { v > 700f -> maxPx; v < -700f -> 0f; off.value > maxPx / 2f -> maxPx; else -> 0f }
            onOpenChange(target == 0f)
            off.animateTo(target, spec, initialVelocity = v)
        })
        .glass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), strength = 1.15f)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(44.dp).height(5.dp).background(Color.White.copy(alpha = .7f), CircleShape))
            content()
        }
    }
}

/** A page you can throw. Drag it; let go with speed (or past a third of the way) and it flies off, otherwise it springs back with a wobble. */
@Composable fun FlickCard(canPrev: Boolean, canNext: Boolean, onFlick: (Int) -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    var wPx by remember { mutableFloatStateOf(1f) }
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val drag = rememberDraggableState { d ->
        val goingPrev = x.value + d > 0
        val resist = if ((goingPrev && !canPrev) || (!goingPrev && !canNext)) .3f else 1f      // rubber-band at the first / last page
        scope.launch(start = CoroutineStart.UNDISPATCHED) { x.snapTo(x.value + d * resist) }
    }
    Box(modifier.onSizeChanged { wPx = it.width.toFloat().coerceAtLeast(1f) }
        .graphicsLayer {
            translationX = x.value; rotationZ = x.value / wPx * 14f; cameraDistance = 12f * density
            val s = 1f - minOf(abs(x.value) / wPx, 1f) * .06f; scaleX = s; scaleY = s
        }
        .draggable(drag, Orientation.Horizontal, onDragStopped = { v ->
            val dir = if (abs(v) > 1400f) (if (v > 0) 1 else -1) else if (abs(x.value) > wPx * .32f) (if (x.value > 0) 1 else -1) else 0
            val allowed = (dir > 0 && canPrev) || (dir < 0 && canNext)
            if (dir != 0 && allowed) {
                x.animateTo(dir * wPx * 1.25f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium), initialVelocity = v)
                onFlick(if (dir > 0) -1 else 1)
                x.snapTo(0f)
            } else x.animateTo(0f, spring(dampingRatio = .5f, stiffness = 300f), initialVelocity = v)
        }), content = content)
}

// ---------------------------------------------------------------- 3. shared-element transition (thumbnail -> full page)
/**
 * Hold one of these per screen. Mark each thumbnail with Modifier.expandSource(state, key); call state.expand(key) on tap.
 * ExpandHost then grows the thumbnail's own rectangle (position, size and corner radius) into the full page.
 */
class ExpandState {
    var key: String? by mutableStateOf(null)
        internal set
    var from: Rect by mutableStateOf(Rect.Zero)
        internal set
    val progress = Animatable(0f)
    internal val bounds = HashMap<String, Rect>()
    suspend fun expand(k: String) { from = bounds[k] ?: Rect.Zero; key = k; progress.snapTo(0f); progress.animateTo(1f, spring(dampingRatio = .85f, stiffness = 140f)) }
    suspend fun collapse() { progress.animateTo(0f, spring(dampingRatio = .9f, stiffness = 220f)); key = null }
}
fun Modifier.expandSource(st: ExpandState, key: String): Modifier = this.onGloballyPositioned { st.bounds[key] = it.boundsInRoot() }

/** [cover] is what the thumbnail looks like (it fades out while growing); [page] is the full-screen content (it fades in). */
@Composable fun ExpandHost(st: ExpandState, modifier: Modifier = Modifier, cover: @Composable (String) -> Unit, page: @Composable (String) -> Unit, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    var host by remember { mutableStateOf(Rect.Zero) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = st.key != null) { scope.launch { st.collapse() } }
    Box(modifier.onGloballyPositioned { host = it.boundsInRoot() }) {
        content()
        val k = st.key
        if (k != null && host.width > 1f) {
            val f = st.progress.value
            fun lerp(a: Float, b: Float) = a + (b - a) * f
            val from = st.from
            val l = lerp(from.left - host.left, 0f); val t = lerp(from.top - host.top, 0f)
            val w = lerp(from.width, host.width); val h = lerp(from.height, host.height)
            val corner = lerp(20f, 0f)
            Box(Modifier.offset { IntOffset(l.roundToInt(), t.roundToInt()) }.size(with(d) { w.toDp() }, with(d) { h.toDp() })
                .clip(RoundedCornerShape(corner.dp)).background(Color.White)) {
                Box(Modifier.matchParentSize().alpha((1f - f * 2.2f).coerceIn(0f, 1f))) { cover(k) }
                Box(Modifier.requiredSize(with(d) { host.width.toDp() }, with(d) { host.height.toDp() }).alpha(((f - .4f) / .6f).coerceIn(0f, 1f))) { page(k) }
            }
        }
    }
}
