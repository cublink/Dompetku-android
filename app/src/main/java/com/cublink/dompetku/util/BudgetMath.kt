package com.cublink.dompetku.util

import java.util.Calendar

/** Rencana bulanan buatan pengguna. [fixedIncome] 0 berarti belum ada rencana. */
data class BudgetPlan(
    val fixedIncome: Long = 0L,
    val savingsPercent: Int = 20,
    /** 0 = dihitung otomatis dari pembayaran hutang yang tercatat. */
    val installment: Long = 0L,
    val emergencyPercent: Int = 40,
    val debtPercent: Int = 30
)

object BudgetMath {
    const val SALARY_CATEGORY = "Gaji"
    const val GOJEK_COST_CATEGORY = "Operasional Gojek"
    private const val PAYDAY = 25
    private fun Record.inCategory(name: String) = category.trim().equals(name, ignoreCase = true)
    private const val DAY_MS = 24L * 60 * 60 * 1000

    enum class Kind { INCOME, EXPENSE, DEBT_PAYMENT }

    data class Record(val time: Long, val kind: Kind, val amount: Long, val category: String)

    data class Period(val start: Long, val end: Long, val totalDays: Int, val dayNumber: Int) {
        val daysLeft get() = totalDays - dayNumber + 1
        operator fun contains(time: Long) = time >= start && time < end
    }

    data class Status(
        val period: Period,
        val hasPlan: Boolean,
        val installment: Long,
        val savingsTarget: Long,
        /** Pendapatan tetap dikurangi cicilan dan tabungan. */
        val baseAllowance: Long,
        /** Cicilan + tabungan melebihi pendapatan tetap. */
        val shortfall: Long,
        val irregular: Long,
        val emergencyShare: Long,
        val debtShare: Long,
        val freeShare: Long,
        val budget: Long,
        val spent: Long,
        val spentToday: Long,
        /** Sisa jatah untuk hari ini; minus berarti sudah lewat. */
        val todayLeft: Long,
        val savingsSafe: Long,
        val salaryRecorded: Boolean,
        val cashLeft: Long
    ) {
        val remaining get() = budget - spent
        val tooFast get() = budget > 0L && spent > budget * period.dayNumber / period.totalDays * 11 / 10
    }

    private fun startOfDay(time: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /**
     * Awal periode untuk gajian di bulan (bulan [now] + [offset]). Tanggal 25, mundur ke Jumat kalau
     * jatuh di akhir pekan. Kalau gaji dicatat lebih awal (libur nasional), pakai tanggal catatannya.
     */
    private fun periodStart(now: Long, offset: Int, salaryTimes: List<Long>): Long {
        val cal = startOfDay(now).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, offset)
            set(Calendar.DAY_OF_MONTH, PAYDAY)
        }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> cal.add(Calendar.DAY_OF_MONTH, -1)
            Calendar.SUNDAY -> cal.add(Calendar.DAY_OF_MONTH, -2)
        }
        val planned = cal.timeInMillis
        val earliest = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -7) }.timeInMillis
        val recorded = salaryTimes.filter { it >= earliest && it < planned }.minOrNull()
        return recorded?.let { startOfDay(it).timeInMillis } ?: planned
    }

    fun period(now: Long, salaryTimes: List<Long>): Period {
        val starts = (-2..2).map { periodStart(now, it, salaryTimes) }
        val index = starts.indexOfLast { it <= now }
        val start = starts[index]
        val end = starts[index + 1]
        fun days(from: Long, to: Long) = Math.round((to - from).toDouble() / DAY_MS).toInt()
        return Period(start, end, days(start, end), days(start, startOfDay(now).timeInMillis) + 1)
    }

    /**
     * Perkiraan cicilan per bulan: nilai tengah pembayaran tiap hutang yang belum lunas, supaya
     * sekali bayar ekstra tidak menggeser angkanya. [debts] = (sisa hutang, riwayat pembayaran).
     */
    fun autoInstallment(debts: List<Pair<Long, List<Long>>>): Long = debts.sumOf { (remaining, payments) ->
        if (remaining <= 0L || payments.isEmpty()) 0L
        else minOf(remaining, payments.sorted()[(payments.size - 1) / 2])
    }

    fun status(
        plan: BudgetPlan,
        manualBudget: Long,
        records: List<Record>,
        autoInstallment: Long,
        now: Long
    ): Status {
        val period = period(
            now,
            records.filter { it.kind == Kind.INCOME && it.inCategory(SALARY_CATEGORY) }.map { it.time }
        )
        val current = records.filter { it.time in period }
        val incomes = current.filter { it.kind == Kind.INCOME }
        val expenses = current.filter { it.kind == Kind.EXPENSE }
        val debtPaid = current.filter { it.kind == Kind.DEBT_PAYMENT }.sumOf { it.amount }

        val otherIncome = incomes.filterNot { it.inCategory(SALARY_CATEGORY) }.sumOf { it.amount }
        val gojekCost = expenses.filter { it.inCategory(GOJEK_COST_CATEGORY) }.sumOf { it.amount }
        val irregular = maxOf(0L, otherIncome - gojekCost)

        // Biaya Gojek dipotong dari hasil; hanya kelebihannya yang memakan jatah belanja
        val costOverflow = maxOf(0L, gojekCost - otherIncome)
        val living = expenses.filterNot { it.inCategory(GOJEK_COST_CATEGORY) }
        val spent = living.sumOf { it.amount } + costOverflow
        val today = startOfDay(now).timeInMillis
        val spentToday = living.filter { it.time >= today && it.time < today + DAY_MS }.sumOf { it.amount }

        val hasPlan = plan.fixedIncome > 0L
        val installment = if (plan.installment > 0L) plan.installment else autoInstallment
        val savings = if (hasPlan) plan.fixedIncome * plan.savingsPercent / 100 else 0L
        val afterFixed = plan.fixedIncome - installment - savings
        val base = if (hasPlan) maxOf(0L, afterFixed) else manualBudget
        val emergency = if (hasPlan) irregular * plan.emergencyPercent / 100 else 0L
        val debtExtra = if (hasPlan) irregular * plan.debtPercent / 100 else 0L
        val free = if (hasPlan) irregular - emergency - debtExtra else 0L
        val budget = base + free

        val todayLeft = (budget - (spent - spentToday)) / maxOf(1, period.daysLeft) - spentToday
        val over = maxOf(0L, spent - budget)

        return Status(
            period = period,
            hasPlan = hasPlan,
            installment = installment,
            savingsTarget = savings,
            baseAllowance = base,
            shortfall = if (hasPlan) maxOf(0L, -afterFixed) else 0L,
            irregular = irregular,
            emergencyShare = emergency,
            debtShare = debtExtra,
            freeShare = free,
            budget = budget,
            spent = spent,
            spentToday = spentToday,
            todayLeft = todayLeft,
            savingsSafe = maxOf(0L, savings - over),
            salaryRecorded = incomes.any { it.inCategory(SALARY_CATEGORY) },
            cashLeft = incomes.sumOf { it.amount } - expenses.sumOf { it.amount } - debtPaid
        )
    }
}
