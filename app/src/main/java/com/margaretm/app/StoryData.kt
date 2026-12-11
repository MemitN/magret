package com.margaretm.app

// =====================================================================================
//  StoryData.kt  -  pure Kotlin. The story library, plus helpers used by the reader.
//  Every built-in story is original, written in short sentences with plenty of sight words.
//  Each comprehension question knows WHICH PAGE holds its answer and the exact phrase, so when a
//  child answers wrong the reader can turn back to that page and highlight the evidence.
// =====================================================================================
data class Page(val text: String, val scene: String, val mood: Int = 0)
/** A comprehension question. [page] is the 0-based page where the answer lives and [clue] is the phrase that proves it. */
data class Quest(val q: String, val right: String, val wrong: List<String>, val page: Int, val clue: String)
data class Book(val id: String, val title: String, val emoji: String, val level: Int, val pages: List<Page>, val quiz: List<Quest>, val mine: Boolean = false) {
    val wordCount get() = pages.sumOf { wordsOf(it.text).size }
}

fun wordsOf(text: String): List<String> = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
fun bare(w: String): String = w.filter { it.isLetterOrDigit() || it == '\'' }
/** Splits a page into sentences, each a list of words (punctuation stays attached so the voice pauses naturally). */
fun sentencesOf(text: String): List<List<String>> {
    val out = mutableListOf<MutableList<String>>(); var cur = mutableListOf<String>()
    for (w in wordsOf(text)) { cur.add(w); if (w.last() in ".!?") { out.add(cur); cur = mutableListOf() } }
    if (cur.isNotEmpty()) out.add(cur)
    return out
}

private fun b(id: String, title: String, emoji: String, level: Int, pages: List<Page>, quiz: List<Quest>) = Book(id, title, emoji, level, pages, quiz)
private fun pg(text: String, scene: String, mood: Int = 0) = Page(text, scene, mood)
private fun q(q: String, right: String, wrong: List<String>, page: Int, clue: String) = Quest(q, right, wrong, page, clue)

val library: List<Book> = listOf(
    b("kofi", "Kofi's Kite", "🪁", 2, listOf(
        pg("Kofi wanted to fly a kite. He had sticks and paper, but no kite yet.", "🧒🪵📄", 1),
        pg("First, he made a shape with four sides. Two sides were short. Two sides were long.", "🔷📏", 1),
        pg("He put the short sides together at the top. He put the long sides together at the bottom.", "🪁⬆️", 0),
        pg("Then Kofi added a long tail with bows. The tail made the kite stay straight.", "🪁🎀🎀🎀", 4),
        pg("The wind came. Whoosh! The kite went up, up, up into the blue sky.", "🪁💨☁️", 1),
        pg("Kofi laughed and laughed. He had built a kite, and it could fly!", "🧒🪁🌤️", 0)),
        listOf(q("What did Kofi want to fly?", "A kite", listOf("A plane", "A bird"), 0, "fly a kite"),
            q("What did the tail have on it?", "Bows", listOf("Stars", "Flowers"), 3, "tail with bows"),
            q("How many sides did the shape have?", "Four", listOf("Three", "Six"), 1, "four sides"))),
    b("mimi", "Mimi the Cat", "🐱", 1, listOf(
        pg("This is Mimi. Mimi is a cat.", "🐱", 0),
        pg("Mimi can jump. Mimi can run.", "🐱🏃", 2),
        pg("Mimi sees a mat. It is a red mat.", "🟥🐱", 4),
        pg("Mimi sits on the mat. Purr, purr, purr.", "🐱😊", 4),
        pg("Mimi is happy.", "🐱❤️", 0)),
        listOf(q("What is Mimi?", "A cat", listOf("A dog", "A hen"), 0, "Mimi is a cat"),
            q("What colour is the mat?", "Red", listOf("Blue", "Green"), 2, "red mat"))),
    b("apple", "The Big Red Apple", "🍎", 1, listOf(
        pg("Look at the tree. It is a big tree.", "🌳", 2),
        pg("I see an apple. It is red. It is big.", "🍎", 4),
        pg("Ben can not reach it. He can jump, but it is too high.", "🧒⬆️", 0),
        pg("Ben gets a box. He stands on the box. Now he can reach.", "📦🧒🍎", 0),
        pg("Ben gets the apple. Yum, yum, yum!", "🍎😋", 4)),
        listOf(q("What did Ben stand on?", "A box", listOf("A chair", "A rock"), 3, "stands on the box"),
            q("Why could Ben not reach the apple?", "It was too high", listOf("It was green", "It was small"), 2, "too high"))),
    b("rain", "Rain, Rain", "🌧️", 1, listOf(
        pg("The sky is grey. Rain, rain, rain.", "🌧️", 1),
        pg("Pat has a red coat. Pat has big boots.", "🧒🧥👢", 1),
        pg("Pat jumps in the puddle. Splash!", "🧒💦", 1),
        pg("The sun comes out. Look! A rainbow.", "☀️🌈", 0),
        pg("Pat says, \"I love the rain!\"", "🧒🌈❤️", 4)),
        listOf(q("What did Pat jump in?", "A puddle", listOf("A pond", "A bed"), 2, "jumps in the puddle"),
            q("What came after the rain?", "A rainbow", listOf("Snow", "A bus"), 3, "A rainbow"))),
    b("garden", "Zola's Garden", "🌻", 2, listOf(
        pg("Zola has a small garden behind her house. She planted a seed in the soil.", "🌱🏡", 2),
        pg("Every morning, Zola gave the seed some water. She said, \"Grow, little seed, grow.\"", "💧🌱", 2),
        pg("For many days, nothing happened. Zola felt a little sad.", "☁️😔", 5),
        pg("Then one morning, she saw something green. A tiny leaf was poking out!", "🌿✨", 2),
        pg("The leaf grew into a tall stem. At the top was a big yellow flower.", "🌻", 0),
        pg("Bees came to visit the flower. Zola smiled. Waiting was worth it.", "🐝🌻😊", 0)),
        listOf(q("What did Zola give the seed every morning?", "Water", listOf("Milk", "Sand"), 1, "some water"),
            q("What colour was the flower?", "Yellow", listOf("Pink", "Blue"), 4, "big yellow flower"),
            q("Who came to visit the flower?", "Bees", listOf("Birds", "Frogs"), 5, "Bees came"))),
    b("turtle", "The Slow Turtle", "🐢", 2, listOf(
        pg("Tilly the turtle was very slow. All her friends were fast.", "🐢", 2),
        pg("One day, Rabbit said, \"Let's have a race to the big tree!\"", "🐰🌳", 0),
        pg("Rabbit ran fast. Then he stopped to eat some clover.", "🐰🍀", 2),
        pg("Tilly kept going. Step by step, she never stopped.", "🐢👣", 2),
        pg("Rabbit fell asleep in the sun. Tilly walked past him, quietly.", "😴☀️🐢", 0),
        pg("Tilly reached the tree first! Slow and steady wins the race.", "🐢🏆🌳", 4)),
        listOf(q("Who was very slow?", "Tilly", listOf("Rabbit", "Bear"), 0, "very slow"),
            q("What did Rabbit do instead of racing?", "He fell asleep", listOf("He went home", "He swam"), 4, "fell asleep"),
            q("Who won the race?", "Tilly", listOf("Rabbit", "Nobody"), 5, "reached the tree first"))),
    b("moon", "Moon Picnic", "🌙", 2, listOf(
        pg("Grandma and Ayo sat outside at night. The sky was full of stars.", "🌌👵🧒", 5),
        pg("\"Let's have a picnic under the moon,\" said Grandma.", "🌙🧺", 5),
        pg("Grandma opened her basket. Inside were bread, mangoes and sweet milk.", "🍞🥭🥛", 3),
        pg("Ayo ate a juicy mango. Sticky juice ran down his chin!", "🥭😋", 3),
        pg("They looked up at the moon. It looked like a big, round, silver coin.", "🌕🪙", 5),
        pg("Ayo yawned. Grandma hummed a song, and soon he was fast asleep.", "😴🎶", 5)),
        listOf(q("Where did they have the picnic?", "Under the moon", listOf("In a boat", "At school"), 1, "picnic under the moon"),
            q("What did Ayo eat?", "A mango", listOf("A cake", "An egg"), 3, "juicy mango"),
            q("What did the moon look like?", "A silver coin", listOf("A red ball", "A cheese"), 4, "silver coin"))),
    b("market", "Baba's Market", "🧺", 2, listOf(
        pg("On Saturday, Nia went to the market with Baba. It was busy and loud.", "🛒👨‍👧", 0),
        pg("There were red tomatoes, green beans and yellow bananas on every stall.", "🍅🫘🍌", 2),
        pg("Baba bought six oranges. Nia counted them one by one.", "🍊🍊🍊🍊🍊🍊", 0),
        pg("Then a little dog ran by and knocked over a basket. Oops!", "🐕🧺", 4),
        pg("Nia helped to pick up the fruit. The seller said, \"Thank you, kind girl.\"", "🧒🍊😊", 4),
        pg("Nia smiled all the way home. Helping felt good.", "🧒🏠😊", 0)),
        listOf(q("How many oranges did Baba buy?", "Six", listOf("Four", "Ten"), 2, "six oranges"),
            q("What knocked over the basket?", "A dog", listOf("A cat", "The wind"), 3, "little dog"),
            q("How did Nia feel at the end?", "Happy", listOf("Angry", "Scared"), 5, "Helping felt good"))),
    b("boat", "Sam Builds a Boat", "⛵", 3, listOf(
        pg("Sam lived next to a wide, blue lake. He wanted a boat of his very own.", "🏞️🧒", 1),
        pg("He found an old plank of wood in the shed. He sawed it into a long shape with a pointed end.", "🪵🪚", 0),
        pg("Sam tied a sheet to a tall stick. That was the sail. He pushed the stick into the middle of the boat.", "⛵", 1),
        pg("He pushed the boat into the water. It wobbled, and Sam held his breath.", "🌊😬", 1),
        pg("The boat did not sink! It floated gently while the wind filled the sail.", "⛵💨", 1),
        pg("\"I did it!\" Sam shouted. \"I built a boat, and it really floats!\"", "🧒🙌⛵", 0),
        pg("Sam drew a picture of his boat that night, so he would remember his great day forever.", "🖍️🌙", 3)),
        listOf(q("What did Sam use for the sail?", "A sheet", listOf("A coat", "A towel"), 2, "tied a sheet"),
            q("What happened when Sam pushed the boat into the water?", "It floated", listOf("It sank", "It flew"), 4, "did not sink"),
            q("What did Sam do that night?", "Drew a picture", listOf("Sailed again", "Went fishing"), 6, "drew a picture"))),
    b("star", "The Shy Little Star", "⭐", 3, listOf(
        pg("High in the night sky lived a tiny star named Pip. Pip was very shy.", "🌌⭐", 5),
        pg("The other stars twinkled brightly, but Pip hid behind a cloud. \"I am too small,\" she whispered.", "☁️⭐", 5),
        pg("One night, a little boat was lost at sea. The sailors could not see the shore.", "⛵🌊", 5),
        pg("Pip took a deep breath and came out from behind the cloud. She twinkled as brightly as she could.", "⭐✨", 5),
        pg("The sailors saw her light and turned their boat toward home. They were safe!", "⛵🏠", 3),
        pg("From that night on, Pip never hid again. Even a small light can help someone find the way.", "⭐💛", 0)),
        listOf(q("Where did Pip hide?", "Behind a cloud", listOf("Under a tree", "In the sea"), 1, "behind a cloud"),
            q("Who needed help finding the shore?", "Sailors", listOf("Farmers", "Birds"), 2, "sailors could not see"),
            q("What is the lesson of the story?", "Small lights can help", listOf("Stars are noisy", "Clouds are bad"), 5, "small light can help"))),
    b("beach", "A Day at the Beach", "🏖️", 3, listOf(
        pg("The sun was hot and the sky was clear. Amara and her brother ran down to the beach.", "☀️🏖️🏃", 0),
        pg("They built a sandcastle with four towers and a deep moat around it.", "🏰🪣", 0),
        pg("A big wave came and washed the moat away. They laughed and built it again.", "🌊😂", 1),
        pg("Then Amara found a shiny pink shell. She held it to her ear and heard the ocean.", "🐚👂", 4),
        pg("Her brother found a tiny crab. It scuttled sideways into the water. \"Goodbye, crab!\" he called.", "🦀🌊", 1),
        pg("At sunset, they walked home with sandy feet and full hearts.", "🌅👣", 3)),
        listOf(q("How many towers did the sandcastle have?", "Four", listOf("Two", "Seven"), 1, "four towers"),
            q("What colour was the shell?", "Pink", listOf("White", "Black"), 3, "shiny pink shell"),
            q("What did the crab do?", "Scuttled into the water", listOf("Pinched Amara", "Hid in the sand"), 4, "scuttled sideways")))
)

/** Turns text typed by a child (or parent) into a readable book. Pages hold two sentences; each page is illustrated by emoji matching words it contains. */
fun bookFromText(id: String, title: String, text: String): Book {
    val sents = sentencesOf(text.trim()).map { it.joinToString(" ") }
    val pages = sents.chunked(2).mapIndexed { i, ss ->
        val joined = ss.joinToString(" "); val found = wordsOf(joined).mapNotNull { w -> bank.firstOrNull { it.w.equals(bare(w), true) }?.e }.distinct().take(3)
        Page(joined, found.joinToString("").ifEmpty { "✨" }, i % 6)
    }.ifEmpty { listOf(Page(text.trim().ifEmpty { "Once upon a time..." }, "✨", 0)) }
    return Book(id, title.ifBlank { "My story" }, "✏️", 0, pages, emptyList(), mine = true)
}

/** Which words of [text] form the [clue] phrase? Used to highlight the evidence when a child answers a question wrong. */
fun clueRange(text: String, clue: String): IntRange? {
    val w = wordsOf(text).map { bare(it).lowercase() }; val c = wordsOf(clue).map { bare(it).lowercase() }.filter { it.isNotEmpty() }
    if (c.isEmpty() || c.size > w.size) return null
    for (i in 0..w.size - c.size) if (c.indices.all { w[i + it] == c[it] }) return i until i + c.size
    return null
}
