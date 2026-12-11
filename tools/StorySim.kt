import com.margaretm.app.*
fun chk(c: Boolean, m: String) { if (!c) { println("FAIL: $m"); kotlin.system.exitProcess(1) } else println("ok   $m") }
fun main() {
    chk(library.map { it.id }.toSet().size == library.size, "story ids unique (${library.size} stories)")
    for (b in library) {
        chk(b.pages.isNotEmpty() && b.quiz.isNotEmpty(), "${b.title}: has pages (${b.pages.size}) and questions (${b.quiz.size})")
        for (qu in b.quiz) {
            chk(qu.page in b.pages.indices, "${b.title}: '${qu.q}' points to a real page")
            chk(b.pages[qu.page].text.contains(qu.clue, ignoreCase = true), "${b.title}: clue '${qu.clue}' is really on page ${qu.page + 1}")
            chk(clueRange(b.pages[qu.page].text, qu.clue) != null, "${b.title}: clue words can be highlighted (${qu.clue})")
            chk(qu.wrong.none { it.equals(qu.right, true) } && qu.wrong.size >= 2, "${b.title}: answers distinct")
        }
        for (p in b.pages) chk(sentencesOf(p.text).flatten().size == wordsOf(p.text).size, "${b.title}: sentence split keeps every word")
    }
    val levels = library.groupBy { it.level }.mapValues { it.value.size }; println(levels)
    val mine = bookFromText("m1", "", "I have a cat. The cat is big! We play in the sun. It is fun.")
    chk(mine.pages.size == 2 && mine.pages[0].scene.contains("🐱") && mine.mine, "custom story -> ${mine.pages.size} pages, illustrated '${mine.pages[0].scene}'")
    chk(bookFromText("e", "t", "").pages.size == 1, "empty custom story is safe")
    println(sentencesOf("Hello there. How are you? Fine"))
    println("ALL PASSED")
}
