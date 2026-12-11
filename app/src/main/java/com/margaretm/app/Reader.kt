package com.margaretm.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================================
//  Reader.kt  -  Story Time.
//   * StoryLibrary : a bookshelf. Tap a cover and it GROWS into the book (shared-element transition).
//   * StoryReader  : pages you can flick, "Read to me" with every word lighting up as it is spoken, tap any word to
//                    hear it or sound it out, bigger/smaller text, a scrubber to jump around, auto page-turn.
//   * Questions    : after the last page. A wrong answer is never just "wrong": the app turns back to the page that holds the
//                    answer, highlights the exact words, reads them aloud, and lets the child try again.
//   * StoryWriter  : children write their own story; the app reads it back to them.
// =====================================================================================
private val libMesh = listOf(Color(0xFF1A1033), Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
/** Page mood -> three colours (a base and two glows). */
private val moods = listOf(
    listOf(Color(0xFFFF8A3D), Color(0xFFFFC857), Color(0xFFFF5E78)),
    listOf(Color(0xFF2B8CFF), Color(0xFF3DD6F5), Color(0xFF7C6CF2)),
    listOf(Color(0xFF1E9E6A), Color(0xFF7BE495), Color(0xFF39B8A8)),
    listOf(Color(0xFF6D28D9), Color(0xFFEC4899), Color(0xFF4F46E5)),
    listOf(Color(0xFFE5487F), Color(0xFFFFA3B5), Color(0xFFB97CF0)),
    listOf(Color(0xFF0B1B3A), Color(0xFF1F4E79), Color(0xFF3B2F7E)))
private fun moodOf(id: String) = moods[(id.hashCode() and 0x7fffffff) % moods.size]
private val DarkGlass = Brush.verticalGradient(listOf(Color(0xE6101A33), Color(0xD9101A33)))

/** Words that wrap onto new lines like a paragraph. */
@Composable private fun WordFlow(modifier: Modifier = Modifier, hSpace: Dp = 4.dp, vSpace: Dp = 6.dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val hs = hSpace.roundToPx(); val vs = vSpace.roundToPx()
        val ps = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        var x = 0; var y = 0; var rowH = 0; val pos = ArrayList<IntOffset>()
        for (p in ps) {
            if (x > 0 && x + p.width > constraints.maxWidth) { x = 0; y += rowH + vs; rowH = 0 }
            pos.add(IntOffset(x, y)); x += p.width + hs; rowH = maxOf(rowH, p.height)
        }
        layout(constraints.maxWidth, (y + rowH).coerceAtLeast(constraints.minHeight)) { ps.forEachIndexed { i, p -> p.placeRelative(pos[i]) } }
    }
}

// ----------------------------------------------------------------------------- library
@Composable fun StoryLibrary(name: String, done: Set<String>, mine: List<Book>, v: Voice, fx: Sfx, onFinished: (Book, Int, Int) -> Unit,
                             onSave: (String, String) -> String, onDelete: (String) -> Unit, back: () -> Unit) {
    val ex = remember { ExpandState() }; val scope = rememberCoroutineScope()
    val sc = rememberScrollState(); val sfx = remember(sc) { ScrollFxState(sc) }
    var del by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { v.say("Story time, $name! Pick a book to read.") }
    DisposableEffect(Unit) { onDispose { v.stop() } }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
        MeshGradient(libMesh, Modifier.matchParentSize())
        ExpandHost(ex, Modifier.fillMaxSize(),
            cover = { k -> Box(Modifier.fillMaxSize()) { library.firstOrNull { it.id == k }?.let { BookFace(it, k in done) } ?: mine.firstOrNull { it.id == k }?.let { BookFace(it, k in done) } ?: Box(Modifier.fillMaxSize().background(Color(0xFFFFFFFF))) } },
            page = { k ->
                key(k) {
                    if (k == "__new") StoryWriter(v, onSave = { t, s -> val id = onSave(t, s); ex.from = ex.bounds["__new"] ?: ex.from; ex.key = id }, close = { scope.launch { ex.collapse() } })
                    else (library.firstOrNull { it.id == k } ?: mine.firstOrNull { it.id == k })?.let { b -> StoryReader(b, name, v, fx, onFinished) { scope.launch { ex.collapse() } } }
                }
            }) {
            CompositionLocalProvider(LocalScrollFx provides sfx) {
                Column(Modifier.fillMaxSize().scrollViewport(sfx).verticalScroll(sc).padding(14.dp), Arrangement.spacedBy(12.dp)) {
                    // header: drifts up slower than the page and the book spins a little as you scroll (parallax + scrubbing)
                    Row(Modifier.fillMaxWidth().graphicsLayer { translationY = sc.value * .45f; alpha = (1f - sc.value / 420f).coerceIn(0f, 1f) }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).glass(CircleShape).clickable { back() }, Alignment.Center) { Text("←", color = Color.White, fontSize = 20.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text("Story Time", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Read with me, or read on your own", fontSize = 12.sp, color = Color.White.copy(alpha = .85f)) }
                        Text("📚", fontSize = 44.sp, modifier = Modifier.graphicsLayer { rotationZ = sc.value * .12f; scaleX = 1f + sc.value / 900f; scaleY = scaleX })
                    }
                    Text("${done.size} of ${library.size} stories finished", fontSize = 12.sp, color = Color.White.copy(alpha = .85f), modifier = Modifier.scrollFx(1))
                    listOf(1 to "STARTER STORIES · short and sweet", 2 to "GROWING READERS", 3 to "BIG READERS · longer tales").forEachIndexed { si, (lv, title) ->
                        Column(Modifier.scrollFx(si), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(title, fontSize = 11.sp, color = Color.White.copy(alpha = .8f), letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) { library.filter { it.level == lv }.forEach { b -> shelfBook(b, b.id in done, ex, scope, fx) } }
                        }
                    }
                    Column(Modifier.scrollFx(3), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("MY STORIES · written by me ✏️", fontSize = 11.sp, color = Color.White.copy(alpha = .8f), letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(width = 130.dp, height = 176.dp).expandSource(ex, "__new").live(accent = Color(0xFFFFE066), corner = 20f, idle = true)
                                .glass(RoundedCornerShape(20.dp), strength = .9f).clickable { fx.tap(); scope.launch { ex.expand("__new") } }, Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("✏️", fontSize = 40.sp); Text("Write a story", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center) } }
                            mine.forEach { b -> Box { shelfBook(b, b.id in done, ex, scope, fx)
                                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).background(Color(0x99000000), CircleShape).clickable { del = b.id }, Alignment.Center) { Text("✕", color = Color.White, fontSize = 11.sp) } } }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        del?.let { id -> Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { del = null }, Alignment.Center) {
            Column(Modifier.padding(30.dp).glass(RoundedCornerShape(24.dp), strength = 1.6f).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Delete this story?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(44.dp).glass(RoundedCornerShape(14.dp)).clickable { del = null }, Alignment.Center) { Text("Keep it", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(Warn).clickable { onDelete(id); del = null }, Alignment.Center) { Text("Delete", color = Color.White, fontWeight = FontWeight.SemiBold) }
                }
            } } }
    }
}

@Composable private fun shelfBook(b: Book, read: Boolean, ex: ExpandState, scope: CoroutineScope, fx: Sfx) {
    Box(Modifier.size(width = 130.dp, height = 176.dp).expandSource(ex, b.id).live(accent = Color.White, corner = 20f).clip(RoundedCornerShape(20.dp)).clickable { fx.tap(); scope.launch { ex.expand(b.id) } }) { BookFace(b, read) }
}

@Composable private fun BookFace(b: Book, read: Boolean) {
    val c = moodOf(b.id)
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c[0], c[2])))) {
        Box(Modifier.align(Alignment.CenterStart).width(8.dp).fillMaxSize().background(Color.Black.copy(alpha = .18f)))      // the spine
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(b.emoji, fontSize = 44.sp)
            Column { Text(b.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 18.sp, maxLines = 2)
                Text(if (b.level == 0) "my story" else "level ${b.level} · ${b.pages.size} pages", fontSize = 10.sp, color = Color.White.copy(alpha = .85f)) }
        }
        if (read) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color(0xFF1FA971), CircleShape).padding(horizontal = 7.dp, vertical = 2.dp)) { Text("✓ read", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

// ----------------------------------------------------------------------------- reader
@Composable fun StoryReader(book: Book, name: String, v: Voice, fx: Sfx, onFinished: (Book, Int, Int) -> Unit, close: () -> Unit) {
    val scope = rememberCoroutineScope(); val pal = LocalPal.current
    var idx by remember { mutableIntStateOf(0) }
    var active by remember { mutableIntStateOf(-1) }
    var reading by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var word by remember { mutableStateOf<String?>(null) }
    var phase by remember { mutableIntStateOf(0) }           // 0 = reading, 1 = questions, 2 = finished
    var right by remember { mutableIntStateOf(0) }
    val last = book.pages.lastIndex
    val page = book.pages[idx.coerceIn(0, last)]
    val c = moods[page.mood.coerceIn(0, moods.lastIndex)]
    val c0 by animateColorAsState(c[0], tween(900), label = "m0"); val c1 by animateColorAsState(c[1], tween(900), label = "m1"); val c2 by animateColorAsState(c[2], tween(900), label = "m2")

    LaunchedEffect(Unit) { v.say(Coach.storyStart(book.title), Mood.STORY) }
    DisposableEffect(Unit) { onDispose { v.stop() } }

    fun finishReading() {
        if (book.quiz.isEmpty()) { phase = 2; onFinished(book, 0, 0); v.say(Coach.storyEnd(name), Mood.CHEER) }
        else { phase = 1; v.say("Now let's see what you remember. Here come some questions.", Mood.NORMAL) }
    }
    fun speakPage() {
        reading = true; active = -1
        v.readAloud(sentencesOf(book.pages[idx].text), Mood.STORY, { active = it }) {
            reading = false; active = -1
            if (auto && v.on && phase == 0) scope.launch { delay(900); if (phase == 0 && !reading) { if (idx < last) { idx++; speakPage() } else finishReading() } }
        }
    }
    fun go(d: Int) { v.stop(); reading = false; active = -1; word = null; idx = (idx + d).coerceIn(0, last) }

    Box(Modifier.fillMaxSize()) {
        MeshGradient(listOf(c0.copy(alpha = 1f), c1, c2, c0), Modifier.matchParentSize())
        if (phase == 0) Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.spacedBy(10.dp)) {
            // top bar
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).glass(CircleShape).clickable { v.stop(); close() }, Alignment.Center) { Text("←", color = Color.White, fontSize = 18.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${book.emoji} ${book.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                    if (last > 0) Slider(idx.toFloat(), { n -> val t = n.roundToInt(); if (t != idx) { v.stop(); reading = false; active = -1; word = null; idx = t } }, valueRange = 0f..last.toFloat(), steps = (last - 1).coerceAtLeast(0),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = .3f), activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
                        modifier = Modifier.height(22.dp))
                }
                Text("${idx + 1}/${book.pages.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            // the page: flick it away to turn
            FlickCard(canPrev = idx > 0, canNext = idx < last, onFlick = { d -> go(d) }, modifier = Modifier.fillMaxWidth().weight(1f)) {
                key(idx) {
                    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                        Scene(page.scene)
                        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp)).background(DarkGlass).border(1.dp, Color.White.copy(alpha = .3f), RoundedCornerShape(26.dp))) {
                            val ws = wordsOf(page.text)
                            WordFlow(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
                                ws.forEachIndexed { i, w ->
                                    val on = i == active
                                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) Color(0xFFFFE066) else Color.Transparent)
                                        .clickable { word = bare(w); v.say(bare(w).lowercase(), Mood.NORMAL) }.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                        Text(w, fontSize = (26f * scale).sp, lineHeight = (34f * scale).sp, color = if (on) Color(0xFF1B1B1B) else Color.White, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // word helper (tap any word)
            word?.let { w ->
                Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), strength = 1.4f).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(w, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(w.filter { it.isLetter() }.lowercase().toList().joinToString("  ·  "), fontSize = 14.sp, color = Color.White.copy(alpha = .9f))
                    }
                    ReadBtn("🔊") { v.say(w.lowercase()) }
                    Spacer(Modifier.width(6.dp)); ReadBtn("🐢") { v.say(Coach.soundOut(w), Mood.SOFT) }
                    Spacer(Modifier.width(6.dp)); ReadBtn("✕") { word = null }
                }
            }
            // controls
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), strength = 1.2f).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ReadBtn("◀", enabled = idx > 0) { go(-1) }
                Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(16.dp)).background(pal.a1).clickable { fx.tap(); if (reading) { v.stop(); reading = false; active = -1 } else speakPage() }, Alignment.Center) {
                    Text(if (reading) "⏸ Stop" else "▶ Read to me", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                ReadBtn("A−") { scale = (scale - .12f).coerceAtLeast(.76f) }
                ReadBtn("A+") { scale = (scale + .12f).coerceAtMost(1.5f) }
                ReadBtn(if (auto) "🔁" else "1×") { auto = !auto }
                if (idx < last) ReadBtn("▶") { go(1) } else ReadBtn("✔") { v.stop(); finishReading() }
            }
        }
        if (phase >= 1) QuestionPane(book, name, v, fx, phase == 2, { r -> right = r; phase = 2; onFinished(book, r, book.quiz.size) }, right, { v.stop(); phase = 0; idx = 0 }, close)
    }
}

@Composable private fun ReadBtn(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).alpha(if (enabled) 1f else .35f).glass(RoundedCornerShape(16.dp)).clickable(enabled = enabled, onClick = onClick), Alignment.Center) { Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

/** The picture for a page: each emoji floats on its own rhythm. */
@Composable private fun Scene(scene: String) {
    val clock = LocalClock.current
    val items = remember(scene) { val bi = java.text.BreakIterator.getCharacterInstance(); bi.setText(scene); val out = ArrayList<String>(); var s = bi.first(); var e = bi.next(); while (e != java.text.BreakIterator.DONE) { out.add(scene.substring(s, e)); s = e; e = bi.next() }; out.filter { it.isNotBlank() }.take(5) }
    Row(Modifier.fillMaxWidth().height(86.dp), Arrangement.Center, Alignment.CenterVertically) {
        items.forEachIndexed { i, e -> Text(e, fontSize = if (items.size > 3) 44.sp else 60.sp, modifier = Modifier.padding(horizontal = 4.dp).graphicsLayer { translationY = sin((clock?.value ?: 0f) * 8f + i * 1.3f) * 7.dp.toPx(); rotationZ = sin((clock?.value ?: 0f) * 8f + i) * 4f }) }
    }
}

// ----------------------------------------------------------------------------- questions (with the "look back" correction)
@Composable private fun QuestionPane(book: Book, name: String, v: Voice, fx: Sfx, finished: Boolean, onDone: (Int) -> Unit, rightFirst: Int, again: () -> Unit, close: () -> Unit) {
    val scope = rememberCoroutineScope(); val pal = LocalPal.current
    var qi by remember { mutableIntStateOf(0) }
    var tries by remember { mutableIntStateOf(0) }
    var firstTry by remember { mutableIntStateOf(0) }
    var look by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    var wrongPicks by remember { mutableStateOf(setOf<String>()) }
    var good by remember { mutableStateOf<String?>(null) }
    val q = book.quiz[qi.coerceIn(0, book.quiz.lastIndex)]
    val opts = remember(qi) { (listOf(q.right) + q.wrong).shuffled() }
    LaunchedEffect(qi, finished) { if (!finished) v.say(q.q, Mood.ASK) }

    fun next() { if (qi < book.quiz.lastIndex) { qi++; tries = 0; look = false; reveal = false; wrongPicks = emptySet(); good = null } else onDone(firstTry) }
    fun pick(o: String) {
        if (look || reveal || good != null) return
        if (o == q.right) {
            if (tries == 0) firstTry++
            good = o; fx.good(); v.say(if (tries == 0) Coach.storyQuestionRight(name) else Coach.fixedIt(name), Mood.CHEER)
            scope.launch { delay(1500); next() }
        } else {
            tries++; wrongPicks = wrongPicks + o; fx.bad()
            if (tries == 1) { look = true; v.say(Coach.oops(name) + " " + Coach.lookBack(q.page + 1) + " " + book.pages[q.page].text, Mood.SOFT) }
            else { reveal = true; good = q.right; v.say("It was ${q.right.lowercase()}. Page ${q.page + 1} says: ${q.clue}. Let's keep going.", Mood.SOFT); scope.launch { delay(3800); next() } }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0x88000000))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            if (finished) {
                Confetti(book.id)
                Text("🎉", fontSize = 56.sp)
                Text("You finished ${book.title}!", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                val stars = when { rightFirst >= book.quiz.size -> 3; rightFirst * 2 >= book.quiz.size -> 2; else -> 1 }
                Text("★".repeat(stars) + "☆".repeat(3 - stars), fontSize = 38.sp, color = Color(0xFFFFD166))
                Text("$rightFirst of ${book.quiz.size} answers right first time", fontSize = 14.sp, color = Color.White.copy(alpha = .9f))
                LaunchedEffect(Unit) { v.say(Coach.storyEnd(name) + (if (stars == 3) " You got every answer right!" else " You're getting better every time."), Mood.CHEER) }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(48.dp).glass(RoundedCornerShape(16.dp)).clickable { again() }, Alignment.Center) { Text("Read again", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(pal.a1).clickable { close() }, Alignment.Center) { Text("More stories", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            } else {
                Text("Question ${qi + 1} of ${book.quiz.size}", fontSize = 12.sp, color = Color.White.copy(alpha = .8f), letterSpacing = 1.4.sp)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(DarkGlass).border(1.dp, Color.White.copy(alpha = .3f), RoundedCornerShape(24.dp)).padding(18.dp)) {
                    Text(q.q, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                if (look) {
                    // the correction: go back to the page that has the answer and light up the exact words
                    val pg = book.pages[q.page]; val hl = clueRange(pg.text, q.clue)
                    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp), strength = 1.5f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📖 Let's look back at page ${q.page + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        WordFlow(Modifier.fillMaxWidth()) { wordsOf(pg.text).forEachIndexed { i, w ->
                            Text(w, fontSize = 20.sp, color = if (hl != null && i in hl) Color(0xFF1B1B1B) else Color.White, fontWeight = if (hl != null && i in hl) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.background(if (hl != null && i in hl) Color(0xFFFFE066) else Color.Transparent, RoundedCornerShape(6.dp)).padding(horizontal = 3.dp)) } }
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f).height(44.dp).glass(RoundedCornerShape(14.dp)).clickable { v.say(pg.text, Mood.STORY) }, Alignment.Center) { Text("🔊 Hear it again", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                            Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(pal.a1).clickable { look = false; v.say(Coach.tryAgain(name), Mood.SOFT) }, Alignment.Center) { Text("Try again ▶", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        }
                    }
                } else {
                    opts.forEach { o ->
                        val st = when { good == o -> 1; o in wrongPicks -> 2; else -> 0 }
                        Box(Modifier.fillMaxWidth().height(58.dp).alpha(if (st == 2) .45f else 1f).clip(RoundedCornerShape(20.dp))
                            .background(when (st) { 1 -> Color(0xFF1FA971); 2 -> Color(0x66E5484D); else -> Color(0x33FFFFFF) }).border(1.dp, Color.White.copy(alpha = .4f), RoundedCornerShape(20.dp))
                            .clickable(enabled = st == 0) { pick(o) }, Alignment.Center) { Text(o, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
                    }
                    if (reveal) Text("Page ${q.page + 1} says: ${q.clue}", fontSize = 13.sp, color = Color(0xFFFFE066), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------- write your own story
@Composable private fun StoryWriter(v: Voice, onSave: (String, String) -> Unit, close: () -> Unit) {
    val pal = LocalPal.current
    var title by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { v.say("Write your very own story! Type a few sentences, and then I'll read it back to you.") }
    DisposableEffect(Unit) { onDispose { v.stop() } }
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(Panel2, Shape12).border(1.dp, Hair, Shape12).clickable { close() }, Alignment.Center) { Text("←", color = Ink, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp)); Text("Write a story ✏️", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        OutlinedTextField(title, { title = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
        OutlinedTextField(text, { text = it.take(800) }, Modifier.fillMaxWidth().height(220.dp), label = { Text("Once upon a time...") })
        Text("Tip: use full stops. Every two sentences become a new page, with pictures for the words I know!", fontSize = 12.sp, color = Muted)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(52.dp).background(Panel2, RoundedCornerShape(16.dp)).border(1.dp, Hair, RoundedCornerShape(16.dp)).clickable { if (text.isNotBlank()) v.say(text, Mood.STORY) }, Alignment.Center) { Text("🔊 Hear it", color = Ink, fontWeight = FontWeight.SemiBold) }
            Box(Modifier.weight(1f).height(52.dp).alpha(if (text.isBlank()) .4f else 1f).background(pal.a1, RoundedCornerShape(16.dp)).clickable(enabled = text.isNotBlank()) { v.stop(); onSave(title, text) }, Alignment.Center) { Text("Save & read", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}
