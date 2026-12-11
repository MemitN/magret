package com.margaretm.app

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// =====================================================================================
//  ShapeLab.kt  -  "Shape Lab": children BUILD shapes from a brief ("make a kite") by tapping corners on a
//  grid and dragging them (corners snap to the grid with a springy bounce). The app checks the shape against the
//  brief, and when it is wrong it never just says "wrong":
//     1. it says WHAT is wrong in plain words (with the real side lengths / angles), flashing the bad parts red
//     2. a clue, then a faded outline of the model answer ("Show me")
//     3. "Fix it with me": the corners glide, one by one, onto the nearest correct shape while the voice explains
//     4. the child must then build it again themselves (a shape the app fixed does not earn stars)
//  Free Build lets a child make anything; the app names what they made.
//  Effects: mesh gradient, glass panels, spotlight cards, shared-element expand, spring sheet + snapping corners.
// =====================================================================================
private val labMesh = listOf(Color(0xFF0B1030), Color(0xFF4F46E5), Color(0xFF0EA5A5), Color(0xFFDB2777), Color(0xFF2563EB))

private fun segDist(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x; val aby = b.y - a.y; val l2 = abx * abx + aby * aby
    val t = if (l2 < 1e-3f) 0f else (((p.x - a.x) * abx + (p.y - a.y) * aby) / l2).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + abx * t), p.y - (a.y + aby * t))
}
private fun unit(a: Offset, b: Offset): Offset { val d = b - a; val l = d.getDistance().coerceAtLeast(1e-3f); return Offset(d.x / l, d.y / l) }
private fun chOf(k: String): Challenge? = challenges.firstOrNull { it.id == k }

// ----------------------------------------------------------------------------- menu
@Composable fun ShapeLab(name: String, best: Map<String, Int>, found: Set<String>, v: Voice, fx: Sfx, onWin: (String, Int) -> Unit, onFound: (String) -> Unit, back: () -> Unit) {
    val ex = remember { ExpandState() }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { v.say("Welcome to the Shape Lab, $name! Pick a shape to build, or make anything you like.") }
    DisposableEffect(Unit) { onDispose { v.stop() } }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
        MeshGradient(labMesh, Modifier.matchParentSize())
        ExpandHost(ex, Modifier.fillMaxSize(),
            cover = { k -> Box(Modifier.fillMaxSize().background(Color(0xFF1B2250)), Alignment.Center) { ShapeCardFace(k, best[k] ?: 0) } },
            page = { k ->
                key(k) {
                    val ch = chOf(k)
                    val nextId = ch?.let { c -> challenges.getOrNull(challenges.indexOf(c) + 1)?.id }
                    ShapeEditor(ch, name, found, v, fx, onWin, onFound,
                        onNext = nextId?.let { n -> { ex.from = ex.bounds[n] ?: ex.from; ex.key = n } },
                        close = { scope.launch { ex.collapse() } })
                }
            }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).glass(CircleShape).clickable { back() }, Alignment.Center) { Text("←", color = Color.White, fontSize = 20.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column { Text("Shape Lab", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Build it. Fix it. Make it fly.", fontSize = 12.sp, color = Color.White.copy(alpha = .8f)) }
                }
                labCard("free", best, Modifier.fillMaxWidth().height(92.dp), fx, ex, scope)
                (1..3).forEach { lv ->
                    Text(when (lv) { 1 -> "LEVEL 1 · EASY"; 2 -> "LEVEL 2 · TRICKIER"; else -> "LEVEL 3 · CHALLENGE" }, fontSize = 11.sp, color = Color.White.copy(alpha = .75f), letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                    challenges.filter { it.level == lv }.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                            row.forEach { c -> labCard(c.id, best, Modifier.weight(1f).height(150.dp), fx, ex, scope) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable private fun labCard(k: String, best: Map<String, Int>, modifier: Modifier, fx: Sfx, ex: ExpandState, scope: kotlinx.coroutines.CoroutineScope) {
    Box(modifier.expandSource(ex, k).live(accent = Color(0xFF9AD0FF), corner = 22f, idle = k == "free")
        .glass(RoundedCornerShape(22.dp), strength = .8f).clickable { fx.tap(); scope.launch { ex.expand(k) } }, Alignment.Center) {
        ShapeCardFace(k, best[k] ?: 0)
    }
}

@Composable private fun ShapeCardFace(k: String, stars: Int) {
    val ch = chOf(k)
    if (ch == null) {
        Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✨", fontSize = 40.sp); Spacer(Modifier.width(14.dp))
            Column { Text("Free Build", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Make anything you like. I'll tell you what it is!", fontSize = 12.sp, color = Color.White.copy(alpha = .85f)) }
        }
    } else Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Canvas(Modifier.size(70.dp)) {
            val t = ch.template; val minX = t.minOf { it.x }; val maxX = t.maxOf { it.x }; val minY = t.minOf { it.y }; val maxY = t.maxOf { it.y }
            val s = minOf((size.width - 12f) / (maxX - minX).coerceAtLeast(1f), (size.height - 12f) / (maxY - minY).coerceAtLeast(1f))
            val ox = (size.width - (maxX - minX) * s) / 2f; val oy = (size.height - (maxY - minY) * s) / 2f
            val path = Path().apply { t.forEachIndexed { i, p -> val x = ox + (p.x - minX) * s; val y = oy + (p.y - minY) * s; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
            drawPath(path, Color.White.copy(alpha = .22f)); drawPath(path, Color.White, style = Stroke(4f, join = StrokeJoin.Round))
        }
        Text("${ch.emoji} ${ch.title}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
        Text(if (stars > 0) "★".repeat(stars) + "☆".repeat(3 - stars) else "☆☆☆", fontSize = 13.sp, color = Color(0xFFFFD166))
    }
}

// ----------------------------------------------------------------------------- editor
@Composable private fun ShapeEditor(ch: Challenge?, name: String, found: Set<String>, v: Voice, fx: Sfx, onWin: (String, Int) -> Unit, onFound: (String) -> Unit, onNext: (() -> Unit)?, close: () -> Unit) {
    val pal = LocalPal.current; val scope = rememberCoroutineScope(); val clock = LocalClock.current; val density = LocalDensity.current
    val pts = remember { mutableStateListOf<Pt>() }
    var closed by remember { mutableStateOf(false) }
    var wrong by remember { mutableIntStateOf(0) }; var hints by remember { mutableIntStateOf(0) }; var help by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Check?>(null) }
    var msg by remember { mutableStateOf("") }
    var won by remember { mutableIntStateOf(0) }
    var autoFixed by remember { mutableStateOf(false) }; var fixing by remember { mutableStateOf(false) }; var focus by remember { mutableIntStateOf(-1) }
    var drag by remember { mutableIntStateOf(-1) }; var snapping by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var cv by remember { mutableStateOf(IntSize.Zero) }
    val snapJob = remember { arrayOfNulls<Job>(1) }
    val onWinS by rememberUpdatedState(onWin); val onFoundS by rememberUpdatedState(onFound)
    val pop by animateFloatAsState(if (won > 0) 1f else .8f, spring(dampingRatio = .4f, stiffness = 180f), label = "pop")

    LaunchedEffect(Unit) { v.say(if (ch == null) "Free build! Tap the grid to place corners. Then tap the first dot to close your shape." else Coach.shapeIntro(ch.title) + " " + ch.brief) }
    DisposableEffect(Unit) { onDispose { v.stop() } }

    // ---- geometry helpers (grid units <-> pixels)
    fun cell(): Float { val pad = with(density) { 22.dp.toPx() }; return minOf((cv.width - 2 * pad) / GRID_W, (cv.height - 2 * pad) / GRID_H).coerceAtLeast(1f) }
    fun ox() = (cv.width - cell() * GRID_W) / 2f
    fun oy() = (cv.height - cell() * GRID_H) / 2f
    fun px(p: Pt) = Offset(ox() + p.x * cell(), oy() + p.y * cell())
    fun grid(o: Offset) = Pt((o.x - ox()) / cell(), (o.y - oy()) / cell())
    fun nearVertex(o: Offset, r: Float): Int { var b = -1; var bd = r; pts.forEachIndexed { i, p -> val d = (px(p) - o).getDistance(); if (d < bd) { bd = d; b = i } }; return b }
    fun nearEdge(o: Offset, r: Float): Int { var b = -1; var bd = r; for (i in pts.indices) { val d = segDist(o, px(pts[i]), px(pts[(i + 1) % pts.size])); if (d < bd) { bd = d; b = i } }; return b }
    fun touched() { result = null; autoFixed = false; msg = "" }

    fun closeShape() { closed = true; fx.good(); touched(); if (ch != null) v.say(Coach.shapeClosed()) }

    fun doCheck() {
        if (ch == null || fixing || won > 0) return
        if (!closed) { msg = "Close your shape first. Tap the glowing first dot to join the lines up."; v.say(msg, Mood.SOFT); return }
        if (autoFixed) { msg = Coach.fixedByHelper(); v.say(msg, Mood.SOFT); return }
        val c = evaluate(ch, pts.toList()); result = c
        if (c.passed) {
            val st = shapeStars(hints, wrong); won = st; sheet = false; fx.win(); msg = Coach.shapeWin(ch.title, st, name)
            v.say(msg + " " + ch.fact, Mood.CHEER); onWinS(ch.id, st)
        } else {
            wrong++; fx.bad(); msg = Coach.shapeWrong(name, c.firstFail!!.why); v.say(msg, Mood.SOFT)
            if (wrong >= 2) sheet = true
            if (wrong >= 3) help = 3
        }
    }
    fun giveClue() { if (ch == null) return; help = maxOf(help, 1); hints++; sheet = true; v.say(Coach.hint(1, ch.hint, false), Mood.SOFT) }
    fun showMe() { help = 3; hints++; v.say(Coach.hint(3, "", false), Mood.SOFT) }

    fun fixIt() {
        if (ch == null || fixing || won > 0) return
        fixing = true; hints += 2; sheet = false; msg = ""
        scope.launch {
            val steps = fixSteps(ch, pts.toList())
            v.say(Coach.fixIntro(), Mood.SOFT); delay(1500)
            for (s in steps) {
                v.say(s.say, Mood.SOFT)
                when (s.kind) {
                    FixKind.MOVE -> { focus = s.index; val from = pts[s.index]
                        animate(0f, 1f, animationSpec = spring(dampingRatio = .6f, stiffness = 90f)) { f, _ -> if (s.index in pts.indices) pts[s.index] = Pt(from.x + (s.to.x - from.x) * f, from.y + (s.to.y - from.y) * f) }
                        pts[s.index] = s.to }
                    FixKind.ADD -> { pts.add(s.index, s.to); focus = s.index }
                    FixKind.REMOVE -> { focus = s.index; delay(900); pts.removeAt(s.index) }
                }
                delay(1100); focus = -1
            }
            closed = true; autoFixed = true; fixing = false; focus = -1
            result = evaluate(ch, pts.toList()); msg = Coach.fixDone(); v.say(msg, Mood.CHEER)
        }
    }

    // ---- free build: name what the child made (only once the shape stops moving)
    val busy = drag >= 0 || snapping || fixing
    val named = if (ch == null && closed && !busy && pts.size >= 3) nameOf(Poly(pts.toList())) else null
    LaunchedEffect(named?.key) {
        val n = named ?: return@LaunchedEffect
        if (n.key == "crossed") { fx.bad(); v.say("Oops, your lines cross. Drag a corner to untangle them.", Mood.SOFT) }
        else { v.say(Coach.foundShape(n.name) + " " + n.fact, Mood.CHEER); if (n.key !in found) { fx.star(); onFoundS(n.key) } }
    }
    val live = if (ch != null && closed && pts.size >= 3) evaluate(ch, pts.toList()) else null

    Box(Modifier.fillMaxSize()) {
        MeshGradient(labMesh, Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 72.dp), Arrangement.spacedBy(8.dp)) {
            // ---- top bar + live checklist (glass)
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).glass(CircleShape).clickable { v.stop(); close() }, Alignment.Center) { Text("←", color = Color.White, fontSize = 18.sp) }
                    Spacer(Modifier.width(10.dp))
                    Text(if (ch == null) "✨ Free Build" else "${ch.emoji} ${ch.title}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                    Box(Modifier.size(34.dp).glass(CircleShape).clickable { v.say(ch?.brief ?: "Tap the grid to place corners, then tap the first dot to close the shape.") }, Alignment.Center) { Text("🔊", fontSize = 15.sp) }
                }
                if (ch != null) {
                    Spacer(Modifier.height(6.dp))
                    ch.reqs.forEachIndexed { i, r ->
                        val vd = live?.results?.getOrNull(i)
                        val state = if (vd == null) 0 else if (vd.ok) 1 else if (result != null) 2 else 0
                        Text((when (state) { 1 -> "✅  "; 2 -> "❌  "; else -> "⚪  " }) + r.text, fontSize = 13.sp, color = if (state == 2) Color(0xFFFFB4B4) else if (state == 1) Color(0xFFB9F6CA) else Color.White.copy(alpha = .9f))
                    }
                } else Text(named?.let { "${it.emoji}  ${it.name}" } ?: if (closed) "Looks great!" else "Tap the grid to place corners · tap the first dot to close", fontSize = 13.sp, color = Color.White.copy(alpha = .95f), fontWeight = FontWeight.SemiBold)
            }
            // ---- the paper
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = .07f))) {
                Canvas(Modifier.fillMaxSize().onSizeChanged { cv = it }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { o ->
                                if (won > 0 || fixing) return@detectTapGestures
                                val vi = nearVertex(o, with(density) { 26.dp.toPx() })
                                if (!closed) {
                                    if (vi == 0 && pts.size >= 3) { closeShape(); return@detectTapGestures }
                                    if (vi >= 0 || pts.size >= 12) return@detectTapGestures
                                    val g = grid(o); val sp = snapPt(g)
                                    if (g.x < -.6f || g.x > GRID_W + .6f || g.y < -.6f || g.y > GRID_H + .6f) return@detectTapGestures
                                    if (pts.none { it == sp }) { pts.add(sp); fx.tap(); touched() }
                                } else if (vi < 0 && pts.size < 12) {
                                    val e = nearEdge(o, with(density) { 18.dp.toPx() })
                                    if (e >= 0) { val a = pts[e]; val b = pts[(e + 1) % pts.size]; val sp = snapPt(Pt((a.x + b.x) / 2f, (a.y + b.y) / 2f).let { m -> val g = grid(o); Pt((m.x + g.x) / 2f, (m.y + g.y) / 2f) })
                                        if (sp != a && sp != b) { pts.add(e + 1, sp); fx.tap(); touched() } }
                                }
                            },
                            onLongPress = { o ->
                                if (won > 0 || fixing) return@detectTapGestures
                                val vi = nearVertex(o, with(density) { 28.dp.toPx() })
                                if (vi >= 0) { pts.removeAt(vi); if (pts.size < 3) closed = false; fx.tap(); touched() }
                            })
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { o ->
                                if (won > 0 || fixing) return@detectDragGestures
                                snapJob[0]?.cancel(); snapping = false
                                pts.indices.forEach { i -> pts[i] = snapPt(pts[i]).let { s -> if (dist(s, pts[i]) < .6f) s else pts[i] } }
                                drag = nearVertex(o, with(density) { 34.dp.toPx() })
                            },
                            onDragEnd = {
                                val i = drag; drag = -1
                                if (i in pts.indices) {
                                    val from = pts[i]; val to = snapPt(from); snapping = true
                                    snapJob[0] = scope.launch {
                                        animate(0f, 1f, animationSpec = spring(dampingRatio = .38f, stiffness = 420f)) { f, _ -> if (i in pts.indices) pts[i] = Pt(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f) }
                                        if (i in pts.indices) pts[i] = to
                                        snapping = false
                                    }
                                    fx.tap(); touched()
                                }
                            },
                            onDragCancel = { drag = -1 }
                        ) { change, _ ->
                            change.consume()
                            if (drag in pts.indices) {
                                val g = grid(change.position); val raw = Pt(g.x.coerceIn(0f, GRID_W.toFloat()), g.y.coerceIn(0f, GRID_H.toFloat()))
                                val sn = snapPt(raw); val d = dist(raw, sn)
                                pts[drag] = if (d < .45f) { val k = (1f - d / .45f) * .65f; Pt(raw.x + (sn.x - raw.x) * k, raw.y + (sn.y - raw.y) * k) } else raw        // magnetic pull toward the dots
                            }
                        }
                    }) {
                    val t = clock?.value ?: 0f; val cl = cell(); val pulse = (sin(t * 16f) * .5f + .5f)
                    // dots
                    for (gx in 0..GRID_W) for (gy in 0..GRID_H) drawCircle(Color.White.copy(alpha = .35f), 2.2.dp.toPx(), Offset(ox() + gx * cl, oy() + gy * cl))
                    val vs = pts.map { px(it) }
                    if (vs.isNotEmpty()) {
                        // faded model answer
                        if (ch != null && help >= 3 && won == 0) {
                            val tm = placeTemplate(ch.template, pts.toList()).map { px(it) }
                            val gp = Path().apply { tm.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
                            drawPath(gp, Color(0xFFFFE066).copy(alpha = .14f)); drawPath(gp, Color(0xFFFFE066).copy(alpha = .8f), style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f))))
                            tm.forEach { drawCircle(Color(0xFFFFE066).copy(alpha = .8f), 5.dp.toPx(), it) }
                        }
                        if (won > 0 && ch != null) {
                            val c0 = Offset(vs.map { it.x }.average().toFloat(), vs.map { it.y }.average().toFloat())
                            val bob = sin(t * 16f) * 7.dp.toPx()
                            scale(pop, c0) { rotate(if (ch.id == "kite") sin(t * 8f) * 7f else sin(t * 8f) * 2.5f, c0) { drawAlive(ch.id, vs.map { it + Offset(0f, bob) }, t, pal.a1, pal.a2) } }
                        } else {
                            val n = vs.size; val edges = if (closed) n else n - 1
                            if (closed && n >= 3) {
                                val fill = Path().apply { vs.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
                                drawPath(fill, Brush.linearGradient(listOf(pal.a2.copy(alpha = .45f), pal.a1.copy(alpha = .25f))))
                            }
                            val badE = if (result != null) (result?.failEdges ?: emptySet()) else emptySet()
                            val badC = if (result != null) (result?.failCorners ?: emptySet()) else emptySet()
                            for (i in 0 until edges) {
                                val a = vs[i]; val b = vs[(i + 1) % n]; val bad = i in badE
                                if (bad) drawLine(Color(0xFFFF5C5C).copy(alpha = .35f + .4f * pulse), a, b, 12.dp.toPx(), StrokeCap.Round)
                                drawLine(if (bad) Color(0xFFFF8A8A) else Color.White, a, b, 4.5.dp.toPx(), StrokeCap.Round)
                            }
                            if (closed && n >= 3) {
                                val poly = Poly(pts.toList()); val cen = Offset(vs.map { it.x }.average().toFloat(), vs.map { it.y }.average().toFloat())
                                // tick marks on sides of equal length (the way maths books show it)
                                val groups = ArrayList<MutableList<Int>>()
                                for (i in 0 until n) { val gp = groups.firstOrNull { poly.same(poly.side(it[0]), poly.side(i)) }; if (gp != null) gp.add(i) else groups.add(mutableListOf(i)) }
                                groups.filter { it.size >= 2 }.take(3).forEachIndexed { gi, gp -> gp.forEach { e ->
                                    val a = vs[e]; val b = vs[(e + 1) % n]; val m = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f); val u = unit(a, b); val nrm = Offset(-u.y, u.x)
                                    for (k in 0..gi) { val sh = (k - gi / 2f) * 7.dp.toPx(); val c = m + u * sh; drawLine(Color(0xFFFFE066), c - nrm * 8.dp.toPx(), c + nrm * 8.dp.toPx(), 2.5.dp.toPx(), StrokeCap.Round) } } }
                                // little squares on right angles + side lengths
                                for (i in 0 until n) if (poly.isRight(i)) {
                                    val u1 = unit(vs[i], vs[(i + n - 1) % n]); val u2 = unit(vs[i], vs[(i + 1) % n]); val s = 13.dp.toPx()
                                    val sq = Path().apply { moveTo(vs[i].x + u1.x * s, vs[i].y + u1.y * s); lineTo(vs[i].x + (u1.x + u2.x) * s, vs[i].y + (u1.y + u2.y) * s); lineTo(vs[i].x + u2.x * s, vs[i].y + u2.y * s) }
                                    drawPath(sq, Color(0xFF9AE6B4), style = Stroke(2.dp.toPx()))
                                }
                                for (i in 0 until n) { val a = vs[i]; val b = vs[(i + 1) % n]; val m = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f); val out = unit(cen, m)
                                    text2d(fmtLen(poly.side(i)), m.x + out.x * 17.dp.toPx(), m.y + out.y * 17.dp.toPx(), 12.dp.toPx(), Color.White.copy(alpha = .9f), shadow = false) }
                            }
                            vs.forEachIndexed { i, o ->
                                val isBad = i in badC; val isFocus = i == focus
                                if (i == 0 && !closed && n >= 3) drawCircle(pal.a2.copy(alpha = .35f + .4f * pulse), (14f + 8f * pulse).dp.toPx(), o)
                                if (isFocus || i == drag) drawCircle(Color(0xFFFFE066).copy(alpha = .45f), 20.dp.toPx(), o)
                                if (isBad) drawCircle(Color(0xFFFF5C5C).copy(alpha = .4f + .3f * pulse), 18.dp.toPx(), o)
                                drawCircle(Color.White, 10.dp.toPx(), o)
                                drawCircle(if (isBad) Color(0xFFFF5C5C) else if (i == 0) pal.a1 else Color(0xFF3B4BC8), 10.dp.toPx(), o, style = Stroke(3.dp.toPx()))
                            }
                        }
                    }
                }
                // coach bubble: says what is wrong, in words
                if (msg.isNotEmpty() && won == 0) Box(Modifier.align(Alignment.TopCenter).padding(10.dp).glass(RoundedCornerShape(18.dp), strength = 1.4f).clickable { msg = "" }.padding(12.dp)) {
                    Text("🦊  $msg", fontSize = 13.sp, color = Color.White, lineHeight = 17.sp) }
            }
            // ---- buttons
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                LabBtn("↩ Undo", Modifier.weight(1f), enabled = pts.isNotEmpty() && !fixing && won == 0) { if (closed) closed = false else if (pts.isNotEmpty()) pts.removeAt(pts.lastIndex); touched() }
                LabBtn("🗑 Clear", Modifier.weight(1f), enabled = pts.isNotEmpty() && !fixing && won == 0) { pts.clear(); closed = false; touched(); help = if (help >= 3) 3 else help }
                if (ch != null) {
                    if (!closed) LabBtn("🔗 Close it", Modifier.weight(1.4f), strong = true, enabled = pts.size >= 3 && !fixing) { closeShape() }
                    else LabBtn("✅ Check it", Modifier.weight(1.4f), strong = true, enabled = !fixing && won == 0) { doCheck() }
                } else if (!closed) LabBtn("🔗 Close it", Modifier.weight(1.4f), strong = true, enabled = pts.size >= 3) { closeShape() }
            }
        }
        // ---- help sheet (spring physics: drag it, flick it)
        if (ch != null && won == 0) SpringSheet(sheet, { sheet = it }, peek = 60.dp, full = 280.dp, modifier = Modifier.align(Alignment.BottomCenter)) {
            Text(if (sheet) "💡 Mission & help" else "💡 Need help? Swipe up", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp).clickable { sheet = !sheet })
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(ch.brief, color = Color.White.copy(alpha = .95f), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                if (help >= 1) Text("Clue: ${ch.hint}", color = Color(0xFFFFE066), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
                    LabBtn("💡 Clue", Modifier.weight(1f), enabled = !fixing) { giveClue() }
                    LabBtn("👀 Show me", Modifier.weight(1f), enabled = !fixing) { showMe() }
                    LabBtn("🛠 Fix it with me", Modifier.weight(1.4f), enabled = !fixing) { fixIt() }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        // ---- celebration
        if (won > 0 && ch != null) {
            Confetti(ch.id + won)
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp).glass(RoundedCornerShape(26.dp), strength = 1.5f).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("You built a ${ch.title}!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("★".repeat(won) + "☆".repeat(3 - won), fontSize = 30.sp, color = Color(0xFFFFD166))
                Text(ch.fact, fontSize = 12.sp, color = Color.White.copy(alpha = .9f), textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
                    LabBtn("All shapes", Modifier.weight(1f)) { close() }
                    LabBtn("Again", Modifier.weight(1f)) { pts.clear(); closed = false; won = 0; wrong = 0; hints = 0; help = 0; touched() }
                    if (onNext != null) LabBtn("Next ▶", Modifier.weight(1f), strong = true) { onNext() }
                }
            }
        }
    }
}

@Composable private fun LabBtn(label: String, modifier: Modifier, strong: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPal.current
    Box(modifier.height(46.dp).alpha(if (enabled) 1f else .4f)
        .then(if (strong) Modifier.clip(RoundedCornerShape(16.dp)).background(pal.a1) else Modifier.glass(RoundedCornerShape(16.dp)))
        .clickable(enabled = enabled, onClick = onClick), Alignment.Center) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

// ----------------------------------------------------------------------------- the shape comes alive
private fun DrawScope.drawAlive(id: String, v: List<Offset>, t: Float, a1: Color, a2: Color) {
    val n = v.size; if (n < 3) return
    val c = Offset(v.map { it.x }.average().toFloat(), v.map { it.y }.average().toFloat())
    val path = Path().apply { v.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
    val body = when (id) { "kite" -> Color(0xFFFF6B6B); "house" -> Color(0xFFFFD166); "rhombus" -> Color(0xFF4CC9F0); "square" -> Color(0xFF80ED99); else -> a2 }
    drawPath(path, Brush.linearGradient(listOf(body, body.copy(alpha = .7f)), Offset(c.x - 160f, c.y - 160f), Offset(c.x + 160f, c.y + 160f)))
    val minX = v.minOf { it.x }; val maxX = v.maxOf { it.x }; val minY = v.minOf { it.y }; val maxY = v.maxOf { it.y }
    when (id) {
        "kite" -> {
            drawLine(Color.White.copy(alpha = .85f), v[0], v[2], 2.dp.toPx()); drawLine(Color.White.copy(alpha = .85f), v[1], v[3], 2.dp.toPx())
            val tail = v.indices.maxByOrNull { (v[it] - v[(it + 1) % n]).getDistance() + (v[it] - v[(it + n - 1) % n]).getDistance() } ?: 0
            val d = unit(c, v[tail]); val perp = Offset(-d.y, d.x); val len = minOf(size.width, size.height) * .30f
            var prev = v[tail]
            for (k in 1..36) {
                val u = k / 36f; val p = v[tail] + d * (u * len) + perp * (sin(u * 11f - t * 16f) * 12.dp.toPx() * u)
                drawLine(Color.White, prev, p, 2.5.dp.toPx(), StrokeCap.Round); prev = p
                if (k % 9 == 0) drawCircle(listOf(Color(0xFFFFD166), Color(0xFFF72585), Color(0xFF4CC9F0), Color(0xFF80ED99))[k / 9 - 1], 7.dp.toPx(), p)
            }
        }
        "house" -> {
            val apex = v.indices.minByOrNull { v[it].y } ?: 0
            val roof = Path().apply { moveTo(v[(apex + n - 1) % n].x, v[(apex + n - 1) % n].y); lineTo(v[apex].x, v[apex].y); lineTo(v[(apex + 1) % n].x, v[(apex + 1) % n].y); close() }
            drawPath(roof, Color(0xFFE5383B))
            val bw = maxX - minX; val bh = maxY - minY
            drawRect(Color(0xFF7F5539), Offset(c.x - bw * .09f, maxY - bh * .30f), Size(bw * .18f, bh * .30f))
            drawRect(Color(0xFF9AD0FF), Offset(minX + bw * .14f, c.y), Size(bw * .17f, bw * .17f))
            drawLine(Color.White, Offset(minX + bw * .225f, c.y), Offset(minX + bw * .225f, c.y + bw * .17f), 2.dp.toPx()); drawLine(Color.White, Offset(minX + bw * .14f, c.y + bw * .085f), Offset(minX + bw * .31f, c.y + bw * .085f), 2.dp.toPx())
            text2d("☁️", v[apex].x + bw * .22f + sin(t * 8f) * 8f, v[apex].y - 16.dp.toPx() - (sin(t * 8f) + 1f) * 6.dp.toPx(), 22.dp.toPx(), shadow = false)
        }
        "rhombus" -> {
            v.forEach { drawLine(Color.White.copy(alpha = .6f), c, it, 2.dp.toPx()) }
            text2d("✨", v[0].x + 12.dp.toPx(), v[0].y - 6.dp.toPx(), (18f + 6f * (sin(t * 16f) * .5f + .5f)).dp.toPx(), shadow = false)
        }
        else -> {
            val r = v.minOf { (it - c).getDistance() } * .5f
            listOf(-1f, 1f).forEach { s -> drawCircle(Color.White, r * .2f, Offset(c.x + s * r * .38f, c.y - r * .18f)); drawCircle(Color(0xFF1B2733), r * .09f, Offset(c.x + s * r * .38f, c.y - r * .18f)) }
            drawArc(Color(0xFF1B2733), 20f, 140f, false, Offset(c.x - r * .4f, c.y - r * .12f), Size(r * .8f, r * .55f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
    drawPath(path, Color.White, style = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round))
}
