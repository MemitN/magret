package com.margaretm.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.speech.tts.Voice as TtsVoice
import java.util.Locale

// =====================================================================================
//  Audio.kt  -  all sound in one place.
//   * Sfx    : studio-quality sample effects (res/raw/sfx_*.ogg) played through SoundPool
//   * Music  : a calm ambient loop (res/raw/music_ambient.ogg), pauses with the app
//   * Voice  : the device's best English voice, made EXPRESSIVE (see below), selectable by a parent. If you drop a recorded
//              voice file in res/raw named  v_<words>.ogg  (e.g. v_great_job.ogg, v_a.ogg) it is
//              played instead of the synthetic voice - so a real person can record the app.
// =====================================================================================

val LocalSfx = compositionLocalOf<Sfx?> { null }

class Sfx(private val ctx: Context) {
    var on = true
    private val pool: SoundPool = SoundPool.Builder().setMaxStreams(6)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = HashMap<String, Int>()
    private val ready = HashSet<Int>()
    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) }
        mapOf("tap" to R.raw.sfx_tap, "good" to R.raw.sfx_good, "bad" to R.raw.sfx_bad, "win" to R.raw.sfx_win, "coin" to R.raw.sfx_coin,
            "whoosh" to R.raw.sfx_whoosh, "crash" to R.raw.sfx_crash, "power" to R.raw.sfx_power, "star" to R.raw.sfx_star, "open" to R.raw.sfx_open)
            .forEach { (k, r) -> try { ids[k] = pool.load(ctx, r, 1) } catch (_: Exception) {} }
    }
    private fun play(k: String, vol: Float = 1f, rate: Float = 1f) {
        if (!on) return
        val id = ids[k] ?: return
        if (id in ready) pool.play(id, vol, vol, 1, 0, rate)
    }
    fun tap() = play("tap", .7f)
    fun good() = play("good", .9f)
    fun bad() = play("bad", .8f)
    fun win() = play("win", 1f)
    fun coin() = play("coin", .7f, 0.95f + (Math.random() * .12).toFloat())   // tiny pitch variation so repeats never sound identical
    fun whoosh() = play("whoosh", .5f)
    fun crash() = play("crash", .9f)
    fun power() = play("power", .9f)
    fun star() = play("star", .8f)
    fun open() = play("open", 1f)
    fun close() { try { pool.release() } catch (_: Exception) {} }
}

class Music(private val ctx: Context) {
    private var mp: MediaPlayer? = null
    var on = true
        set(v) { field = v; if (v) resume() else pause() }
    private var paused = false
    private fun ensure(): MediaPlayer? {
        if (mp == null) mp = try { MediaPlayer.create(ctx, R.raw.music_ambient)?.apply { isLooping = true; setVolume(.30f, .30f) } } catch (_: Exception) { null }
        return mp
    }
    fun resume() { paused = false; if (on) try { ensure()?.let { if (!it.isPlaying) it.start() } } catch (_: Exception) {} }
    fun pause() { paused = true; try { mp?.let { if (it.isPlaying) it.pause() } } catch (_: Exception) {} }
    /** Lower the music while the voice speaks. */
    fun duck(low: Boolean) { try { val v = if (low) .12f else .30f; mp?.setVolume(v, v) } catch (_: Exception) {} }
    fun close() { try { mp?.release() } catch (_: Exception) {}; mp = null }
}

/** How a line should sound. Rate/pitch are multipliers on the parent's chosen speed. */
enum class Mood(val rate: Float, val pitch: Float) {
    NORMAL(1f, 1f), CHEER(1.07f, 1.13f), SOFT(.90f, .93f), STORY(.93f, 1.0f), ASK(1f, 1.07f)
}

/**
 * The voice. Android's text-to-speech is flat when it is handed one long string, so this class speaks like a person:
 *  - the text is split into sentences, each one a separate utterance with a short breath of silence between them
 *  - questions rise, exclamations brighten and speed up, corrections soften and slow down ([Mood])
 *  - pitch and pace wobble by a few percent so a repeated line never sounds identical
 *  - [readAloud] speaks a story sentence by sentence and reports which WORD is being said (read-along highlighting)
 * If a recorded file res/raw/v_<words>.ogg exists, a real human voice is played instead.
 */
class Voice(private val ctx: Context) {
    private var ready = false
    private var tts: TextToSpeech? = null
    private var rec: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())
    private val rnd = java.util.Random()
    var on = true
    var music: Music? = null
    /** Natural pauses, rising questions and tiny variations. Parents can switch it off. */
    var expressive = true
    var rate = 0.9f
        set(v) { field = v; if (ready) tts?.setSpeechRate(v) }
    /** 0 = automatic (best English voice on the phone); n = nth entry of [options]. */
    var pick = 0
        set(v) { field = v; apply() }
    /** True while a read-aloud or a spoken line is in progress (the UI shows Stop instead of Play). */
    var speaking by mutableStateOf(false)
        private set
    private var list: List<TtsVoice> = emptyList()
    val options: List<String> get() = list.mapIndexed { i, v -> "Voice ${i + 1}" + (if (v.quality >= TtsVoice.QUALITY_HIGH) " ✦" else "") + " · ${v.locale.displayCountry.ifEmpty { v.locale.language }}" }

    // read-along bookkeeping
    private class Seg(val words: List<String>, val first: Int, val starts: IntArray)
    private val segs = HashMap<String, Seg>()
    @Volatile private var gen = 0
    @Volatile private var lastId = ""
    @Volatile private var segHasRange = false
    private var onWord: ((Int) -> Unit)? = null
    private var onEnd: (() -> Unit)? = null
    private var ticker: Runnable? = null
    private var curRate = 1f

    init {
        tts = TextToSpeech(ctx) {
            if (it == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                t.language = Locale.US; t.setSpeechRate(rate); t.setPitch(1.0f)
                list = try { t.voices.orEmpty().filter { v -> v.locale.language == "en" && !v.isNetworkConnectionRequired && !v.features.orEmpty().contains("notInstalled") }
                    .sortedWith(compareByDescending<TtsVoice> { v -> v.quality }.thenBy { v -> v.name }) } catch (_: Exception) { emptyList() }
                ready = true; apply()
                t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    private fun cur(u: String?) = u != null && u.startsWith("g${gen}_")
                    override fun onStart(u: String?) {
                        if (!cur(u)) return
                        main.post { music?.duck(true); speaking = true }
                        val s = segs[u]; if (s != null) { segHasRange = false; main.post { onWord?.invoke(s.first) }; scheduleFallback(u!!, s) }
                    }
                    override fun onDone(u: String?) { if (cur(u) && u == lastId) main.post { finish() } }
                    @Deprecated("Deprecated in Java") override fun onError(u: String?) { if (cur(u) && u == lastId) main.post { finish() } }
                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        if (!cur(utteranceId)) return
                        val s = segs[utteranceId] ?: return
                        segHasRange = true
                        var k = 0; for (i in s.starts.indices) if (start >= s.starts[i]) k = i
                        main.post { onWord?.invoke(s.first + k) }
                    }
                })
            }
        }
    }
    private fun apply() { val t = tts ?: return; if (!ready) return; try { if (list.isNotEmpty()) t.voice = list[(if (pick <= 0) 0 else pick - 1).coerceIn(0, list.lastIndex)] } catch (_: Exception) {} }
    private fun slug(t: String) = t.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)

    private fun finish() {
        ticker?.let { main.removeCallbacks(it) }; ticker = null
        music?.duck(false); speaking = false
        val e = onEnd; onEnd = null; onWord = null; e?.invoke()
    }

    /** Strips emoji and symbols (the engine would read their names out loud) and makes SHOUTED words normal words. */
    private fun clean(t: String): String = t.replace(Regex("[\\p{So}\\p{Sk}\\uFE0F\\u200D]"), "").replace("&", " and ")
        .replace(Regex("\\b[A-Z]{2,}\\b")) { it.value.lowercase() }.replace(Regex("\\s+"), " ").trim()

    private fun shape(t: TextToSpeech, sentence: String, mood: Mood, first: Boolean) {
        var pitch = mood.pitch; var r = rate * mood.rate
        if (expressive) {
            when (sentence.trimEnd().lastOrNull()) { '?' -> pitch *= 1.07f; '!' -> { pitch *= 1.05f; r *= 1.04f }; else -> {} }
            if (first && mood == Mood.CHEER) pitch *= 1.03f
            pitch *= 1f + (rnd.nextFloat() - .5f) * .05f; r *= 1f + (rnd.nextFloat() - .5f) * .06f      // a few percent of natural wobble
        } else pitch = 1.04f
        curRate = r.coerceIn(.4f, 1.6f)
        t.setPitch(pitch.coerceIn(.6f, 1.6f)); t.setSpeechRate(curRate)
    }
    private fun pauseAfter(s: String): Long = when (s.trimEnd().lastOrNull()) { '?' -> 330L; '!' -> 260L; '.' -> 300L; ',' -> 140L; else -> 120L }

    fun say(t: String, mood: Mood = Mood.NORMAL) {
        if (!on) return
        // Recorded human voice wins if the file exists in res/raw
        val id = ctx.resources.getIdentifier("v_" + slug(t), "raw", ctx.packageName)
        if (id != 0) {
            try { rec?.release(); rec = MediaPlayer.create(ctx, id)?.apply { setOnCompletionListener { music?.duck(false) }; music?.duck(true); start() }; return } catch (_: Exception) {}
        }
        val e = tts ?: return; if (!ready) return
        stopQuiet()
        val text = clean(t); if (text.isEmpty()) return
        val g = gen
        if (!expressive) { lastId = "g${g}_0"; shape(e, text, mood, true); e.speak(text, TextToSpeech.QUEUE_FLUSH, null, lastId); return }
        val parts = text.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        var n = 0
        parts.forEachIndexed { k, sentence ->
            val uid = "g${g}_${n++}"
            shape(e, sentence, mood, k == 0)
            e.speak(sentence, if (k == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, uid)
            if (k < parts.lastIndex) e.playSilentUtterance(pauseAfter(sentence), TextToSpeech.QUEUE_ADD, "g${g}_${n++}")
            else lastId = uid
        }
    }

    /**
     * Reads [sentences] (each a list of words) in a storyteller's voice and calls [onWord] with the running word number as each
     * word is spoken, so the screen can highlight it. [onEnd] fires when the last sentence finishes. Words in one call are numbered
     * 0, 1, 2 ... across all sentences. If the voice engine can't report word positions, timing is estimated instead.
     */
    fun readAloud(sentences: List<List<String>>, mood: Mood = Mood.STORY, onWord: (Int) -> Unit, onEnd: () -> Unit) {
        stopQuiet()
        val e = tts
        if (!on || !ready || e == null || sentences.isEmpty()) { main.post { onEnd() }; return }
        this.onWord = onWord; this.onEnd = onEnd
        val g = gen; var n = 0; var wi = 0
        sentences.forEachIndexed { k, words ->
            val text = words.joinToString(" ")
            val starts = IntArray(words.size); var pos = 0
            words.forEachIndexed { i, w -> starts[i] = pos; pos += w.length + 1 }
            val uid = "g${g}_${n++}"
            segs[uid] = Seg(words, wi, starts); wi += words.size
            shape(e, text, mood, k == 0)
            e.speak(text, if (k == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, uid)
            if (k < sentences.lastIndex) e.playSilentUtterance(if (expressive) pauseAfter(text) + 120L else 200L, TextToSpeech.QUEUE_ADD, "g${g}_${n++}") else lastId = uid
        }
    }

    /** Estimated word timing for engines that don't report ranges. */
    private fun scheduleFallback(id: String, s: Seg) {
        val h = Runnable { if (!segHasRange && id.startsWith("g${gen}_")) tick(id, s, 1) }
        ticker = h; main.postDelayed(h, 450)
    }
    private fun tick(id: String, s: Seg, i: Int) {
        if (segHasRange || !id.startsWith("g${gen}_") || i >= s.words.size) return
        onWord?.invoke(s.first + i)
        val r = Runnable { tick(id, s, i + 1) }; ticker = r
        main.postDelayed(r, ((130 + 55 * s.words[i].length) / curRate).toLong())
    }

    private fun stopQuiet() {
        gen++; segs.clear(); ticker?.let { main.removeCallbacks(it) }; ticker = null
        onWord = null; onEnd = null
        try { tts?.stop() } catch (_: Exception) {}
        try { rec?.release() } catch (_: Exception) {}; rec = null
    }
    /** Stops talking right now (used by the Stop button and when leaving a screen). */
    fun stop() { stopQuiet(); music?.duck(false); speaking = false }
    fun close() { try { tts?.shutdown() } catch (_: Exception) {}; try { rec?.release() } catch (_: Exception) {} }
}
