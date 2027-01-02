package com.cublink.dompetku.util

/** Persen bulat yang jumlahnya selalu 100: sisa pembagian diberikan ke pecahan terbesar. */
fun wholePercents(amounts: List<Long>): List<Int> {
    val total = amounts.sum()
    if (total <= 0L) return List(amounts.size) { 0 }
    val percents = amounts.map { (it * 100 / total).toInt() }.toMutableList()
    amounts.indices
        .sortedByDescending { amounts[it] * 100 % total }
        .take(100 - percents.sum())
        .forEach { percents[it]++ }
    return percents
}
