package com.margaretm.app

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

// =====================================================================================
//  Geometry.kt  -  pure Kotlin (no Android imports, unit-tested in tools/ShapeSim.kt).
//  The brain of Shape Lab:
//    * Poly        : facts about a polygon (side lengths, angles, parallel, symmetric ...)
//    * nameOf()    : recognises what a child has built ("You made a kite!")
//    * challenges  : the briefs, each with a checklist of requirements
//    * evaluate()  : checks a shape against a brief and explains - in plain words - what is wrong
//    * fixSteps()  : the correction mechanism: moves a wrong shape, one corner at a time, onto
//                    the nearest correct one so a child can SEE what "right" looks like
//  Coordinates are in grid units (1 unit = one little square). y grows downwards, like a screen.
// =====================================================================================
const val GRID_W = 10
const val GRID_H = 12

data class Pt(val x: Float, val y: Float)
fun pt(x: Number, y: Number) = Pt(x.toFloat(), y.toFloat())
fun dist(a: Pt, b: Pt): Float = hypot(a.x - b.x, a.y - b.y)

/** "3" for 3.0, "4.2" for 4.24 - used when we tell a child how long a side is. */
fun fmtLen(x: Float): String = if (abs(x - x.roundToInt()) < .05f) x.roundToInt().toString() else "%.1f".format(java.util.Locale.US, x)

class Poly(val p: List<Pt>) {
    val n get() = p.size
    private fun nx(i: Int) = p[(i + 1) % n]
    private fun pv(i: Int) = p[(i + n - 1) % n]

    /** Length of the side from corner i to corner i+1. */
    fun side(i: Int): Float = dist(p[i], nx(i))
    val sides: List<Float> by lazy { List(n) { side(it) } }
    val area2: Float by lazy { var s = 0f; for (i in 0 until n) s += p[i].x * nx(i).y - nx(i).x * p[i].y; s }   // signed, doubled
    val area: Float get() = abs(area2) / 2f
    private val orient: Float get() = if (area2 >= 0f) 1f else -1f

    /** Signed turn at corner i (radians); positive = turns the same way the polygon winds. */
    private fun turn(i: Int): Float {
        val ax = p[i].x - pv(i).x; val ay = p[i].y - pv(i).y; val bx = nx(i).x - p[i].x; val by = nx(i).y - p[i].y
        return atan2(ax * by - ay * bx, ax * bx + ay * by) * orient
    }
    /** Inside angle at corner i in degrees (can be more than 180 for a "dent"). */
    fun angle(i: Int): Float = 180f - Math.toDegrees(turn(i).toDouble()).toFloat()
    val angles: List<Float> by lazy { List(n) { angle(it) } }

    /** Index list of corners that point inwards (a dent). */
    val dents: List<Int> by lazy { (0 until n).filter { angles[it] > 181f } }
    val convex get() = dents.isEmpty() && area > .01f
    val hasCollinear: Boolean get() = (0 until n).any { abs(angles[it] - 180f) <= 2.5f }

    /** True when no two sides that are not neighbours cross each other. */
    val simple: Boolean by lazy {
        if (n < 3) false else {
            var ok = true
            for (i in 0 until n) for (j in i + 1 until n) {
                if (j == i + 1 || (i == 0 && j == n - 1)) continue
                if (cross(p[i], nx(i), p[j], nx(j))) ok = false
            }
            ok && area > .01f
        }
    }
    private fun cross(a: Pt, b: Pt, c: Pt, d: Pt): Boolean {
        fun o(p: Pt, q: Pt, r: Pt) = (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
        val d1 = o(a, b, c); val d2 = o(a, b, d); val d3 = o(c, d, a); val d4 = o(c, d, b)
        return d1 * d2 < -1e-4f && d3 * d4 < -1e-4f
    }

    // ---- comparisons with a forgiving tolerance (children's fingers are not rulers) ----
    fun same(a: Float, b: Float) = abs(a - b) <= maxOf(.12f, .04f * maxOf(a, b))
    fun isRight(i: Int) = abs(angles[i] - 90f) <= 3f
    val rightCount: Int get() = (0 until n).count { isRight(it) }
    fun parallel(i: Int, j: Int): Boolean {
        val ax = nx(i).x - p[i].x; val ay = nx(i).y - p[i].y; val bx = nx(j).x - p[j].x; val by = nx(j).y - p[j].y
        val la = hypot(ax, ay); val lb = hypot(bx, by); if (la < 1e-3f || lb < 1e-3f) return false
        return abs(ax * by - ay * bx) / (la * lb) <= .0524f      // sin(3 degrees)
    }
    val allSidesEqual get() = n >= 3 && sides.all { same(it, sides[0]) }
    val allAnglesEqual get() = n >= 3 && angles.all { abs(it - angles[0]) <= 3f }

    // quadrilateral facts (only meaningful when n == 4)
    val oppositeEqual get() = n == 4 && same(sides[0], sides[2]) && same(sides[1], sides[3])
    /** Two pairs of equal sides that sit NEXT to each other - the kite signature. */
    val adjacentPairs get() = n == 4 && ((same(sides[0], sides[1]) && same(sides[2], sides[3])) || (same(sides[1], sides[2]) && same(sides[3], sides[0])))
    val parallelPairs: Int get() = if (n != 4) 0 else (if (parallel(0, 2)) 1 else 0) + (if (parallel(1, 3)) 1 else 0)

    /** Is the shape a mirror image of itself across a vertical line? (used for the house) */
    val mirrorVertical: Boolean get() {
        if (n < 3) return false
        val cx = (p.minOf { it.x } + p.maxOf { it.x }) / 2f
        return p.all { a -> p.any { b -> abs((2 * cx - a.x) - b.x) <= .25f && abs(a.y - b.y) <= .25f } }
    }
    val centroid: Pt get() = Pt(p.map { it.x }.average().toFloat(), p.map { it.y }.average().toFloat())
}

// ----------------------------------------------------------------------------- naming
data class Named(val key: String, val name: String, val emoji: String, val fact: String)

/** What did the child make? Used by Free Build mode. */
fun nameOf(poly: Poly): Named? {
    val n = poly.n
    if (n < 3) return null
    if (!poly.simple) return Named("crossed", "A tangle!", "🪢", "Two of the lines cross. Drag a corner so the lines don't touch except at the corners.")
    val s = poly.sides
    return when (n) {
        3 -> {
            val eq = (if (poly.same(s[0], s[1])) 1 else 0) + (if (poly.same(s[1], s[2])) 1 else 0) + (if (poly.same(s[0], s[2])) 1 else 0)
            val right = poly.rightCount >= 1
            when {
                eq == 3 -> Named("equilateral", "Equilateral triangle", "🔺", "All three sides are the same length.")
                right && eq >= 1 -> Named("rightisos", "Right-angled isosceles triangle", "📐", "It has a square corner and two matching sides.")
                right -> Named("righttri", "Right-angled triangle", "📐", "It has one square corner, like the corner of a book.")
                eq >= 1 -> Named("isosceles", "Isosceles triangle", "🔺", "Two sides are the same length.")
                else -> Named("scalene", "Scalene triangle", "🔺", "All three sides are different lengths.")
            }
        }
        4 -> {
            val rc = poly.rightCount
            when {
                poly.allSidesEqual && rc == 4 -> Named("square", "Square", "🟦", "Four equal sides and four square corners.")
                rc == 4 -> Named("rectangle", "Rectangle", "▭", "Four square corners. Opposite sides match.")
                poly.allSidesEqual && poly.parallelPairs == 2 -> Named("rhombus", "Rhombus", "🔷", "Four equal sides, like a square that has been pushed over.")
                poly.parallelPairs == 2 && poly.oppositeEqual -> Named("parallelogram", "Parallelogram", "▱", "Two pairs of parallel sides.")
                poly.adjacentPairs && poly.convex -> Named("kite", "Kite", "🪁", "Two pairs of equal sides that sit next to each other, and the diagonals cross at a right angle.")
                poly.adjacentPairs -> Named("arrowhead", "Arrowhead", "🏹", "A kite with a dent - one corner is pushed inwards.")
                poly.parallelPairs == 1 -> Named("trapezium", "Trapezium", "⏢", "Exactly one pair of parallel sides.")
                else -> Named("quad", "Quadrilateral", "⬠", "Any shape with four straight sides.")
            }
        }
        5 -> if (poly.rightCount >= 2 && poly.mirrorVertical && poly.convex && poly.p.count { v -> v.y == poly.p.minOf { it.y } } == 1)
            Named("house", "House shape", "🏠", "A pentagon with a pointy roof - five sides in all.")
        else if (poly.allSidesEqual && poly.allAnglesEqual) Named("regpent", "Regular pentagon", "⬟", "Five equal sides and five equal angles.")
        else Named("pentagon", "Pentagon", "⬟", "Any shape with five sides.")
        6 -> Named(if (poly.allSidesEqual && poly.allAnglesEqual) "reghex" else "hexagon", if (poly.allSidesEqual && poly.allAnglesEqual) "Regular hexagon" else "Hexagon", "⬡", "A shape with six sides - bees build their honeycomb out of them!")
        7 -> Named("heptagon", "Heptagon", "🔶", "Seven sides and seven corners.")
        8 -> Named("octagon", "Octagon", "🛑", "Eight sides - just like a stop sign.")
        else -> Named("polygon$n", "$n-sided shape", "✨", "A shape with $n sides. Wow, that is a lot of corners!")
    }
}

// ----------------------------------------------------------------------------- requirements
/** The result of testing one requirement. [edges] / [corners] say which parts to flash on screen. */
class Verdict(val ok: Boolean, val why: String = "", val edges: Set<Int> = emptySet(), val corners: Set<Int> = emptySet())
class Req(val text: String, val test: (Poly) -> Verdict)

private fun ok() = Verdict(true)
private fun lens(p: Poly) = p.sides.joinToString(", ") { fmtLen(it) }
private fun angs(p: Poly) = p.angles.joinToString(", ") { "${it.roundToInt()}°" }

private fun corners(k: Int, label: String) = Req("$k corners") { p ->
    if (p.n == k) ok() else Verdict(false, if (p.n < k) "You have ${p.n} corner${if (p.n == 1) "" else "s"}, but a $label needs $k. Tap to add ${k - p.n} more." else "You have ${p.n} corners, but a $label only needs $k. Press and hold a corner to take ${p.n - k} away.")
}
private val noCrossing = Req("Lines don't cross") { p ->
    if (p.simple) ok() else Verdict(false, "Two of your lines cross each other. The sides of a shape should only meet at the corners. Drag a corner to untangle it.")
}
private fun allEqual(label: String) = Req("All sides the same length") { p ->
    if (p.allSidesEqual) ok() else {
        val long = p.sides.indices.filter { !p.same(p.sides[it], p.sides.min()) }.toSet()
        Verdict(false, "Your sides measure ${lens(p)} units. A $label needs every side the same. The red sides are the ones that don't match the shortest one.", edges = long)
    }
}
private fun rights(k: Int, text: String) = Req(text) { p ->
    if (p.rightCount >= k) ok() else Verdict(false, "Only ${p.rightCount} of your corners ${if (p.rightCount == 1) "is a" else "are"} square corner${if (p.rightCount == 1) "" else "s"} (90°), and you need $k. Your corners measure ${angs(p)}. Line the sides up with the grid to get square corners.",
        corners = (0 until p.n).filter { !p.isRight(it) }.toSet())
}
private val notAllRight = Req("Leaning, not square corners") { p ->
    if (p.rightCount < p.n) ok() else Verdict(false, "All your corners are square, so that's a square! A rhombus leans over. Push the top two corners sideways.", corners = (0 until p.n).toSet())
}

class Challenge(val id: String, val title: String, val emoji: String, val level: Int, val brief: String, val reqs: List<Req>,
                val template: List<Pt>, val hint: String, val fact: String)

val challenges: List<Challenge> = listOf(
    Challenge("triangle", "Triangle", "🔺", 1,
        "Let's start easy! Build me a triangle. It's a shape with three straight sides and three corners. Tap the grid to place a corner, then tap your first dot again to close it.",
        listOf(corners(3, "triangle"), noCrossing), listOf(pt(0, 6), pt(6, 6), pt(3, 0)),
        "Three taps make three corners. Then tap the first dot again to join them up.", "Triangles are the strongest shape, which is why bridges and roofs are full of them."),
    Challenge("square", "Square", "🟦", 1,
        "I need a square for a window. A square has four sides that are all exactly the same length, and four square corners. Use the little dots to count the same number of steps each way.",
        listOf(corners(4, "square"), allEqual("square"), rights(4, "4 square corners")), listOf(pt(0, 0), pt(6, 0), pt(6, 6), pt(0, 6)),
        "Pick a number, like 4. Go across 4 dots, down 4 dots, back 4 dots, and up 4 dots.", "A square is also a rectangle and a rhombus. It's a very special shape!"),
    Challenge("rectangle", "Rectangle", "▭", 1,
        "Time to build a door! A rectangle has four square corners, but it's longer than it is tall, so it's not a square. Make the top and bottom match, and the two sides match.",
        listOf(corners(4, "rectangle"), rights(4, "4 square corners"),
            Req("Opposite sides match") { p -> if (p.oppositeEqual) ok() else Verdict(false, "Your sides measure ${lens(p)} units. In a rectangle the top and bottom match, and the left and right match.", edges = p.sides.indices.toSet()) },
            Req("Not a square") { p -> if (!p.allSidesEqual) ok() else Verdict(false, "All four sides are the same, so that's a square! A rectangle is a square that has been stretched. Pull one side longer.") }),
        listOf(pt(0, 0), pt(8, 0), pt(8, 5), pt(0, 5)),
        "Make it 6 across and 3 down. Both pairs of opposite sides will match.", "Doors, phones and books are rectangles."),
    Challenge("isosceles", "Isosceles triangle", "🔺", 2,
        "Let's build a tent! A tent is an isosceles triangle - two of its sides are exactly the same length, and the third side is different.",
        listOf(corners(3, "triangle"), noCrossing,
            Req("Two sides the same") { p -> if (p.n == 3 && (p.same(p.sides[0], p.sides[1]) || p.same(p.sides[1], p.sides[2]) || p.same(p.sides[0], p.sides[2]))) ok() else Verdict(false, "Your sides measure ${lens(p)} units, and none of them match. Move one corner until two sides are the same.", edges = p.sides.indices.toSet()) },
            Req("Not all three the same") { p -> if (!p.allSidesEqual) ok() else Verdict(false, "All three sides match, which makes it an equilateral triangle. For an isosceles one, make just ONE side different.") }),
        listOf(pt(0, 6), pt(6, 6), pt(3, 0)), "Draw a flat bottom, then put the top corner exactly in the middle above it.", "'Isosceles' comes from Greek words meaning 'equal legs'."),
    Challenge("righttri", "Right-angled triangle", "📐", 2,
        "Here's a puzzle: build a triangle with one square corner, like the corner of a book. We call it a right-angled triangle.",
        listOf(corners(3, "triangle"), noCrossing, rights(1, "A square corner (90°)")), listOf(pt(0, 0), pt(0, 6), pt(8, 6)),
        "Start with one straight line going down. Then go along the grid to the side. The corner between them is square.", "Builders use right-angled triangles to check that walls are straight."),
    Challenge("rhombus", "Rhombus", "🔷", 2,
        "Sparkle time! Make a diamond called a rhombus. It has four sides that are all the same length, but it leans over, so its corners are not square.",
        listOf(corners(4, "rhombus"), allEqual("rhombus"), notAllRight), listOf(pt(4, 0), pt(7, 4), pt(4, 8), pt(1, 4)),
        "Try a diamond: up, right, down, left. A 3-across, 4-down step makes every side exactly 5 long!", "A rhombus is a square that's been pushed over, like a squashed box."),
    Challenge("kite", "Kite", "🪁", 2,
        "Kofi wants to fly his kite, but it isn't built yet. Can you make it? A kite has four sides: two short sides next to each other, and two long sides next to each other. No dents, please!",
        listOf(corners(4, "kite"),
            Req("Two pairs of equal sides, side by side") { p ->
                if (p.adjacentPairs) ok() else {
                    val m = p.sides.indices.filter { i -> p.same(p.sides[i], p.sides[(i + 1) % p.n]) }
                    Verdict(false, "Your sides measure ${lens(p)} units. A kite has two short sides that touch, and two long sides that touch. ${if (p.oppositeEqual) "Yours has matching sides that face each other, so it's a rectangle or parallelogram. Slide one corner along so the matching sides sit next to each other." else "Move a corner until the matching sides are neighbours."}",
                        edges = if (m.isEmpty()) p.sides.indices.toSet() else p.sides.indices.filter { it !in m && (it + p.n - 1) % p.n !in m }.toSet().ifEmpty { p.sides.indices.toSet() })
                }
            },
            Req("Short sides differ from long sides") { p ->
                if (!p.allSidesEqual) ok() else Verdict(false, "All four sides match, so that's a rhombus. A rhombus is a kite's cousin! For a kite, make the top two sides shorter than the bottom two.")
            },
            Req("No dents") { p -> if (p.dents.isEmpty()) ok() else Verdict(false, "One corner is pushed inwards. A kite has a dent-free outline. Pull the dented corner outwards.", corners = p.dents.toSet()) }),
        listOf(pt(0, 3), pt(3, 0), pt(6, 3), pt(3, 9)),
        "Make a diamond, then stretch the bottom corner down so the bottom sides are longer than the top.", "Kite diagonals cross at a right angle, and one of them cuts the other exactly in half."),
    Challenge("parallelogram", "Parallelogram", "▱", 3,
        "Let's make a leaning shape called a parallelogram. Its top and bottom are parallel (they never meet) and its left and right sides are parallel too. It leans, so no square corners!",
        listOf(corners(4, "parallelogram"),
            Req("Both pairs of sides parallel") { p -> if (p.parallelPairs == 2) ok() else Verdict(false, "Only ${p.parallelPairs} pair${if (p.parallelPairs == 1) "" else "s"} of your sides ${if (p.parallelPairs == 1) "is" else "are"} parallel. Parallel sides go in the same direction, like railway tracks. Move a corner until both pairs run the same way.", edges = p.sides.indices.toSet()) },
            Req("Leaning, not square corners") { p -> if (p.n == 4 && p.rightCount < 4) ok() else Verdict(false, "All corners are square, so that's a rectangle. Push the top edge sideways to make it lean.") }),
        listOf(pt(0, 6), pt(6, 6), pt(9, 0), pt(3, 0)),
        "Draw a flat bottom. Then draw a flat top the same length, but shifted to the side. Join the ends.", "Your parallelogram's opposite sides are the same length, too!"),
    Challenge("trapezium", "Trapezium", "⏢", 3,
        "Here's a tricky one: build a trapezium. It has four sides, and exactly ONE pair of sides is parallel, like a flat top and a flat bottom of different lengths.",
        listOf(corners(4, "trapezium"),
            Req("Exactly one pair of parallel sides") { p -> if (p.parallelPairs == 1) ok() else Verdict(false, if (p.parallelPairs == 0) "None of your sides are parallel. Make the top and bottom run in exactly the same direction." else "Both pairs are parallel, which makes a parallelogram. A trapezium has only ONE pair. Make the top shorter than the bottom.", edges = p.sides.indices.toSet()) }),
        listOf(pt(0, 6), pt(8, 6), pt(6, 0), pt(2, 0)),
        "Draw a long flat bottom, then a shorter flat top above it.", "In some countries a trapezium is called a trapezoid."),
    Challenge("house", "House", "🏠", 3,
        "Let's build a home! You'll need five corners: two walls that stand straight up, a flat floor, and a pointy roof in the middle. Both sides should look the same.",
        listOf(corners(5, "house"),
            rights(2, "2 square corners (floor)"),
            Req("Same on both sides") { p -> if (p.mirrorVertical) ok() else Verdict(false, "Your house looks different on the left and the right. Put the roof point in the middle, and make the two walls the same height.") },
            Req("Roof is the highest point") { p ->
                val ys = p.p.map { it.y }.sorted()
                if (p.n >= 3 && ys[1] - ys[0] >= .9f) ok() else Verdict(false, "A roof comes to a point at the top. Make one corner higher than all the others.")
            }),
        listOf(pt(0, 9), pt(6, 9), pt(6, 4), pt(3, 0), pt(0, 4)),
        "Draw the floor, two walls going up, and then one roof corner above the middle.", "A pentagon has five sides - your house is one!"),
    Challenge("arrowhead", "Arrowhead", "🏹", 3,
        "Last one! An arrowhead is a kite with a dent. Two long sides and two short sides, but one corner is pushed inwards.",
        listOf(corners(4, "arrowhead"),
            Req("Two pairs of equal sides, side by side") { p -> if (p.adjacentPairs) ok() else Verdict(false, "Your sides measure ${lens(p)} units. Make two long sides that touch, and two short sides that touch.", edges = p.sides.indices.toSet()) },
            Req("One dent") { p -> if (p.dents.size == 1) ok() else Verdict(false, "An arrowhead has one corner pushed inwards. Yours doesn't have a dent yet. Push the bottom middle corner up.", corners = emptySet()) }),
        listOf(pt(3, 0), pt(6, 8), pt(3, 5), pt(0, 8)),
        "Start from a kite, then push the bottom corner up past the line between its neighbours.", "Arrowheads are also called darts."))

data class Check(val results: List<Verdict>, val passed: Boolean) {
    val firstFail: Verdict? get() = results.firstOrNull { !it.ok }
    val failEdges: Set<Int> get() = results.filter { !it.ok }.flatMap { it.edges }.toSet()
    val failCorners: Set<Int> get() = results.filter { !it.ok }.flatMap { it.corners }.toSet()
}

/** Tests a closed shape. An open shape or a line is simply "not finished yet". */
fun evaluate(ch: Challenge, pts: List<Pt>): Check {
    if (pts.size < 3) return Check(ch.reqs.map { Verdict(false, "Place at least three corners and close the shape first.") }, false)
    val poly = Poly(pts)
    val r = ch.reqs.map { it.test(poly) }
    return Check(r, r.all { it.ok })
}

// ----------------------------------------------------------------------------- correction mechanism
enum class FixKind { MOVE, ADD, REMOVE }
/** One animated step of "Fix it with me". [index] refers to the shape as it is just before this step. */
data class FixStep(val kind: FixKind, val index: Int, val to: Pt, val say: String)

/** Slides the template (all-integer coordinates, so lengths and angles stay exact) onto the paper near the child's shape. */
fun placeTemplate(t: List<Pt>, near: List<Pt>): List<Pt> {
    val w = t.maxOf { it.x } - t.minOf { it.x }; val h = t.maxOf { it.y } - t.minOf { it.y }
    var s = 1; while ((s + 1) * w <= GRID_W && (s + 1) * h <= GRID_H && s < 2) s++
    val sc = t.map { Pt((it.x - t.minOf { v -> v.x }) * s, (it.y - t.minOf { v -> v.y }) * s) }
    val cx = if (near.isEmpty()) GRID_W / 2f else near.map { it.x }.average().toFloat()
    val cy = if (near.isEmpty()) GRID_H / 2f else near.map { it.y }.average().toFloat()
    val ox = (cx - w * s / 2f).roundToInt().coerceIn(0, (GRID_W - w * s).roundToInt().coerceAtLeast(0))
    val oy = (cy - h * s / 2f).roundToInt().coerceIn(0, (GRID_H - h * s).roundToInt().coerceAtLeast(0))
    return sc.map { Pt(it.x + ox, it.y + oy) }
}

/** Best cyclic / mirrored matching of [mine] onto [target] (same size lists). Returns target index for each of my corners. */
private fun bestMatch(mine: List<Pt>, target: List<Pt>): List<Int> {
    val k = mine.size; var best = Float.MAX_VALUE; var bestMap = List(k) { it }
    for (rev in listOf(false, true)) for (r in 0 until k) {
        val map = List(k) { i -> if (rev) ((r - i) % k + k) % k else (r + i) % k }
        val cost = (0 until k).sumOf { dist(mine[it], target[map[it]]).toDouble() }.toFloat()
        if (cost < best) { best = cost; bestMap = map }
    }
    return bestMap
}

fun fixSteps(ch: Challenge, pts: List<Pt>): List<FixStep> {
    if (evaluate(ch, pts).passed) return emptyList()      // already right: nothing to fix
    val target = placeTemplate(ch.template, pts); val k = target.size
    val cur = pts.toMutableList(); val steps = mutableListOf<FixStep>()
    // 1. right number of corners
    while (cur.size > k) {
        val worst = cur.indices.maxByOrNull { i -> target.minOf { dist(it, cur[i]) } }!!
        steps += FixStep(FixKind.REMOVE, worst, cur[worst], Coach.fixRemove()); cur.removeAt(worst)
    }
    while (cur.size < k) {
        val miss = target.indices.maxByOrNull { t -> if (cur.isEmpty()) 0f else cur.minOf { dist(it, target[t]) } }!!
        // insert next to the closest existing corner so the outline stays tidy
        val at = if (cur.isEmpty()) 0 else (cur.indices.minByOrNull { dist(cur[it], target[miss]) }!! + 1)
        steps += FixStep(FixKind.ADD, at, target[miss], Coach.fixAdd()); cur.add(at, target[miss])
    }
    // 2. slide every wrong corner onto the model
    val map = bestMatch(cur, target)
    val order = cur.indices.sortedByDescending { dist(cur[it], target[map[it]]) }.filter { dist(cur[it], target[map[it]]) > .2f }
    order.forEachIndexed { n, i -> steps += FixStep(FixKind.MOVE, i, target[map[i]], Coach.fixMove(n, order.size)) }
    return steps
}

/** Applies a step to a list of corners (used by the UI and the tests). */
fun applyFix(pts: List<Pt>, s: FixStep): List<Pt> = pts.toMutableList().also {
    when (s.kind) { FixKind.REMOVE -> it.removeAt(s.index); FixKind.ADD -> it.add(s.index, s.to); FixKind.MOVE -> it[s.index] = s.to }
}

fun snapPt(p: Pt) = Pt(p.x.roundToInt().coerceIn(0, GRID_W).toFloat(), p.y.roundToInt().coerceIn(0, GRID_H).toFloat())

/** Stars for a correct build: fewer helps used = more stars. */
fun shapeStars(hintsUsed: Int, wrongChecks: Int): Int = when { hintsUsed == 0 && wrongChecks == 0 -> 3; hintsUsed <= 1 && wrongChecks <= 2 -> 2; else -> 1 }

