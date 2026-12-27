package com.ord.shared.extensions

/**
 * Returns the Levenshtein distance: the smallest number of single-character
 * replacements, insertions and deletions that turn this string into [other].
 */
fun String.editDistanceTo(other: String): Int {
    var previousRow = IntArray(other.length + 1) { it }

    for (i in 1..length) {
        val currentRow = IntArray(other.length + 1)
        currentRow[0] = i

        for (j in 1..other.length) {
            val replacementCost = if (this[i - 1] == other[j - 1]) 0 else 1
            currentRow[j] = minOf(
                previousRow[j] + 1,
                currentRow[j - 1] + 1,
                previousRow[j - 1] + replacementCost,
            )
        }

        previousRow = currentRow
    }

    return previousRow[other.length]
}
