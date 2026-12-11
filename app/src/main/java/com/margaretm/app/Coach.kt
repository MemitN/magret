package com.margaretm.app

import java.util.Random

// =====================================================================================
//  Coach.kt  -  pure Kotlin. Everything the app SAYS, written the way a kind teacher talks:
//  contractions, the child's name, small reactions ("Ooh!", "Hmm"), and lots of variety so that
//  no line is heard twice in a row. Wrong answers are never "Wrong!" - they are "Not quite yet".
// =====================================================================================
object Coach {
    private val r = Random()
    private var last = ""
    private fun pick(vararg l: String): String {
        var s = l[r.nextInt(l.size)]
        if (l.size > 1) while (s == last) s = l[r.nextInt(l.size)]
        last = s; return s
    }
    private fun nm(name: String, lead: String = ", ") = if (name.isBlank()) "" else "$lead$name"

    fun praise(name: String = ""): String = pick("Yes${nm(name)}! That's it!", "Brilliant${nm(name)}!", "Ooh, well done${nm(name)}!", "You got it!", "That's right! I knew you could do it.",
        "Wonderful${nm(name)}!", "Yes! Super thinking.", "Great job${nm(name)}!", "Spot on!")
    fun streak(n: Int, name: String = ""): String = when {
        n >= 8 -> "Wow${nm(name)}! $n in a row! You're on fire!"
        n >= 5 -> "Five in a row! You're really flying now!"
        else -> "That's $n in a row. Keep it going!"
    }
    /** Said when an answer is wrong. Always warm, never a telling-off. */
    fun oops(name: String = ""): String = pick("Hmm, not quite${nm(name)}. Let's look at it together.", "Ooh, so close! Let's have another look.", "That's okay${nm(name)}. Mistakes help us learn.",
        "Not this time, but you're learning. Listen with me.", "Almost! Let's figure it out together.")
    fun tryAgain(name: String = ""): String = pick("Have another go${nm(name)}. I believe in you!", "Let's try that again, nice and slowly.", "Take your time. There's no rush.", "You can do it. Try once more!")
    fun secondChance(): String = pick("Here's one we'll try again. I think you've got it now!", "Let's try this one again. Ready?", "Second chance! Think about what we just learned.")
    fun fixedIt(name: String = ""): String = pick("You fixed it${nm(name)}! That's how learning works.", "There it is! Now you know it.", "Yes! You turned that one around. Well done!")
    fun hearAgain(): String = pick("Listen again.", "One more time, listen closely.", "Let's listen together.")

    fun hello(name: String): String = pick("Hi $name! What shall we play today?", "Hello $name! I'm so happy to see you.", "Welcome back, $name! Ready for some fun?", "Hey $name! Let's learn something cool.")
    fun goodbye(name: String): String = pick("Great work today, $name. See you soon!", "Bye for now, $name!")

    // ---- Shape Lab ----
    fun shapeIntro(title: String): String = pick("Okay, let's make a $title.", "Today's shape is the $title.", "Ready? Let's build a $title together.")
    fun shapeClosed(): String = pick("Lovely, the shape is closed. Let's see how it looks.", "Nice! Now it's a proper shape.")
    fun checking(): String = pick("Let me look carefully...", "Hmm, let me measure that...", "Okay, checking your shape...")
    fun shapeWin(title: String, stars: Int, name: String = ""): String = when (stars) {
        3 -> pick("Perfect${nm(name)}! You built a $title on your very first try!", "Wow, that's a beautiful $title! Perfect!")
        2 -> pick("Yes${nm(name)}! That's a $title. Lovely work!", "You did it! That's a proper $title.")
        else -> pick("You did it${nm(name)}! Every try made you better. That's a $title!", "There it is, a $title! I'm proud of you.")
    }
    fun shapeWrong(name: String, why: String): String = "${oops(name)} $why"
    fun hint(level: Int, text: String, hasMarks: Boolean): String = when (level) {
        1 -> "Here's a little clue. $text"
        2 -> if (hasMarks) "Look at the parts flashing red. That's where to look." else "Look carefully at your shape and compare it with the checklist."
        else -> "Here's what it looks like. I'll show you the shape as a faded outline. Try to match it."
    }
    fun fixIntro(): String = pick("Let's fix it together. Watch the corners move.", "No worries. I'll show you, then you can try it yourself.")
    fun fixMove(n: Int, total: Int): String = when {
        total <= 1 -> "Let's slide this corner here."
        n == 0 -> "First, let's slide this corner over here."
        n == total - 1 -> "And the last one goes here."
        else -> pick("Now this one.", "Then this corner.", "Next, over here.")
    }
    fun fixAdd(): String = pick("We need one more corner. Here it comes.", "Let's add a corner right here.")
    fun fixRemove(): String = pick("This corner isn't needed. Let's take it away.", "We have one too many. This one can go.")
    fun fixDone(): String = pick("Now it's right! See how it fits? Now you try. Tap clear and build it yourself.", "That's the one! Next, build it yourself. I know you can.")
    fun fixedByHelper(): String = "That one's my work! Clear it and build your own. You can do it."
    fun foundShape(name: String): String = pick("Ooh, you made a $name!", "Look at that. It's a $name!", "That's a $name. Nice shape!")

    // ---- stories ----
    fun storyStart(title: String): String = pick("Let's read $title.", "Are you ready? Here comes $title.", "Okay, snuggle up. This story is called $title.")
    fun storyEnd(name: String = ""): String = pick("The end! That was a lovely story${nm(name)}.", "And that's the end. Well read${nm(name)}!")
    fun lookBack(page: Int): String = "Hmm, let's look back at the story. Listen to page $page again."
    fun storyQuestionRight(name: String = ""): String = pick("Yes! You were listening so well${nm(name)}.", "That's right! Good reading, good thinking.")

    // ---- reading a word out loud letter by letter ----
    fun soundOut(word: String): String {
        val w = word.filter { it.isLetter() }.lowercase(); if (w.length <= 1) return w
        return w.toList().joinToString(", ") + ". " + w
    }

    /** A short, kind explanation of the right answer; used by the "Let's fix it together" card. */
    fun explain(q: Question, name: String = ""): String {
        val right = q.choices[q.answer]; val w = q.word.lowercase()
        return when (q.kind) {
            Kind.FIRST_LETTER -> "$w starts with $right. Say it slowly: $right, $w."
            Kind.LAST_LETTER -> "$w ends with $right. Listen to the end: $w, $right."
            Kind.PICTURE_WORD -> "The word is ${right.lowercase()}. Let's spell it: ${right.lowercase().toList().joinToString(", ")}."
            Kind.MISSING_LETTER -> "The missing letter is $right. Now the word is ${q.word.lowercase().toList().joinToString(", ")}. $w."
            Kind.RHYME -> "${right.lowercase()} rhymes with $w. They sound the same at the end."
            Kind.SIGHT -> "The word was ${right.lowercase()}. Let's say it together: $w."
            Kind.COUNT -> "There are $right. Let's count together: " + (1..(right.toIntOrNull() ?: 1)).joinToString(", ") { it.toString() } + "."
            Kind.CASE -> "The big letter ${q.big} has a small partner: $right."
            Kind.ODD -> "The $w doesn't belong with the others. Look at the other pictures, they're all from the same group."
        }
    }
}
