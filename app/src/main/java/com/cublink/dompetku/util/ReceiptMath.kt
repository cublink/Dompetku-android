package com.cublink.dompetku.util

/** Membagi total struk ke tiap barang: harga dikurangi diskon, jumlahnya sama dengan yang dibayar. */
object ReceiptMath {
    data class Split(val amounts: List<Long>, val leftover: Long)

    /**
     * [gross] harga per baris, [discounts] diskon barang itu, [total] yang benar-benar dibayar (0 = tidak terbaca).
     * Selisih kecil (diskon di akhir struk, pajak, pembulatan) dibagi sebanding harga.
     * Kalau total jauh lebih besar, kemungkinan ada barang terlewat: sisanya dikembalikan sebagai [Split.leftover].
     */
    fun split(gross: List<Long>, discounts: List<Long>, total: Long): Split {
        val net = gross.mapIndexed { i, price -> (price - discounts.getOrElse(i) { 0L }).coerceAtLeast(0L) }
        val sum = net.sum()
        if (total <= 0L || sum <= 0L || total == sum) return Split(net, 0L)
        if (total > sum + sum / 4) return Split(net, total - sum)

        val exact = net.map { it.toDouble() * total / sum }
        val result = exact.map { it.toLong() }.toMutableList()
        var rest = total - result.sum()
        for (i in exact.indices.sortedByDescending { exact[it] - result[it] }) {
            if (rest <= 0L) break
            result[i]++
            rest--
        }
        return Split(result, 0L)
    }
}
