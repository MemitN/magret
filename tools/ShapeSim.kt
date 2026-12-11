import com.margaretm.app.*
import java.util.Random

fun check(c: Boolean, m: String) { if (!c) { println("FAIL: $m"); kotlin.system.exitProcess(1) } else println("ok   $m") }

fun main() {
    // 1. every model answer satisfies its own brief (at the size the helper draws it)
    for (ch in challenges) {
        val placed = placeTemplate(ch.template, emptyList())
        val c = evaluate(ch, placed)
        check(c.passed, "template passes: ${ch.id} ${c.results.filter { !it.ok }.map { it.why }}")
        check(placed.all { it.x in 0f..GRID_W.toFloat() && it.y in 0f..GRID_H.toFloat() }, "template fits the paper: ${ch.id}")
    }
    // 2. recogniser names the model answers correctly
    val expect = mapOf("triangle" to "isosceles", "square" to "square", "rectangle" to "rectangle", "isosceles" to "isosceles", "righttri" to "righttri",
        "rhombus" to "rhombus", "kite" to "kite", "parallelogram" to "parallelogram", "trapezium" to "trapezium", "house" to "house", "arrowhead" to "arrowhead")
    for (ch in challenges) check(nameOf(Poly(ch.template))?.key == expect[ch.id], "recognised ${ch.id} as ${nameOf(Poly(ch.template))?.key}")
    // 3. realistic mistakes are caught with a useful reason
    val kite = challenges.first { it.id == "kite" }
    val rect = listOf(pt(0, 0), pt(6, 0), pt(6, 4), pt(0, 4)); val sq = listOf(pt(0, 0), pt(4, 0), pt(4, 4), pt(0, 4)); val rh = challenges.first { it.id == "rhombus" }.template
    val c1 = evaluate(kite, rect); check(!c1.passed && c1.firstFail!!.why.contains("rectangle"), "rectangle is not a kite -> '${c1.firstFail?.why}'")
    val c2 = evaluate(kite, rh); check(!c2.passed && c2.results.any { !it.ok && it.why.contains("rhombus") }, "rhombus is a kite's cousin, not a kite")
    check(!evaluate(kite, listOf(pt(0, 0), pt(5, 0), pt(5, 5))).passed, "triangle is not a kite")
    check(!evaluate(kite, listOf(pt(0, 0), pt(4, 0), pt(0, 4), pt(4, 4))).passed, "bow-tie rejected")
    check(evaluate(challenges.first { it.id == "square" }, sq).passed, "square passes")
    check(!evaluate(challenges.first { it.id == "rectangle" }, sq).passed, "square is not accepted as the rectangle brief")
    check(evaluate(challenges.first { it.id == "rectangle" }, rect).passed, "rectangle passes")
    check(evaluate(kite, listOf(pt(5, 1), pt(8, 4), pt(5, 10), pt(2, 4))).passed, "kite built elsewhere passes")
    check(evaluate(kite, listOf(pt(5, 10), pt(8, 4), pt(5, 1), pt(2, 4))).passed, "kite built the other way round passes")
    check(evaluate(kite, listOf(pt(0, 5), pt(3, 2), pt(9, 5), pt(3, 8))).passed, "sideways kite passes")
    // dart / concave shapes
    val dart = challenges.first { it.id == "arrowhead" }
    check(!evaluate(kite, dart.template).passed && evaluate(dart, dart.template).passed, "arrowhead is a dented kite")
    // 4. guided correction ALWAYS ends on a correct shape, wherever the pupil started
    val rnd = Random(42); var runs = 0; var totalSteps = 0
    for (ch in challenges) {
        val starts = mutableListOf<List<Pt>>()
        challenges.forEach { starts += it.template }
        repeat(40) { starts += List(1 + rnd.nextInt(8)) { pt(rnd.nextInt(GRID_W + 1), rnd.nextInt(GRID_H + 1)) } }
        starts += emptyList<Pt>()
        for (s in starts) {
            var cur = s; val steps = fixSteps(ch, s)
            for (st in steps) cur = applyFix(cur, st)
            val res = evaluate(ch, cur)
            if (!res.passed) { println("start=$s steps=$steps end=$cur ${res.results.map { it.why }}") }
            check2(res.passed, "fix ${ch.id}"); runs++; totalSteps += steps.size
        }
    }
    check(true, "guided fix reached a correct shape in all $runs runs (avg ${"%.1f".format(totalSteps / runs.toFloat())} steps)")
    // 5. already-correct shapes need no fixing
    for (ch in challenges) check(fixSteps(ch, placeTemplate(ch.template, emptyList())).isEmpty(), "no fix needed for correct ${ch.id}")
    // 6. stars
    check(shapeStars(0, 0) == 3 && shapeStars(1, 1) == 2 && shapeStars(3, 4) == 1, "stars scale with help used")
    println("ALL PASSED")
}
var bad = 0
fun check2(c: Boolean, m: String) { if (!c) { bad++; println("FAIL: $m"); if (bad > 5) kotlin.system.exitProcess(1) } }
