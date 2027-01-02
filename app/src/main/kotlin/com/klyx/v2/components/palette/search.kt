package com.klyx.v2.components.palette

private fun fuzzyScore(query: String, target: String): Int? {
    if (query.isEmpty()) return 0

    val q = query.lowercase()
    val t = target.lowercase()

    if (t == q) return 100
    if (t.startsWith(q)) return 85

    val idx = t.indexOf(q)
    if (idx >= 0) return 70 - idx.coerceAtMost(20)

    // Subsequence match (e.g. "tww" -> "Toggle Word Wrap")
    var qi = 0
    var score = 0
    var lastMatch = -2
    for (ti in t.indices) {
        if (qi < q.length && t[ti] == q[qi]) {
            score += if (ti == lastMatch + 1) 4 else 1 // bonus for consecutive chars
            if (ti == 0 || t[ti - 1] == ' ') score += 3 // bonus for word boundary
            lastMatch = ti
            qi++
        }
    }
    return if (qi == q.length) score else null
}

fun filterPaletteItems(query: String, items: List<PaletteItem>): List<PaletteItem> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return items

    return items
        .mapNotNull { item ->
            val best = listOfNotNull(
                fuzzyScore(trimmed, item.title)?.let { it + 10 },
                fuzzyScore(trimmed, "${item.category}: ${item.title}"),
                item.subtitle?.let { fuzzyScore(trimmed, it) },
                fuzzyScore(trimmed, item.keywords.joinToString(" ")),
            ).maxOrNull()
            best?.let { item to it }
        }
        .sortedByDescending { it.second }
        .map { it.first }
}
